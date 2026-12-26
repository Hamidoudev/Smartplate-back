package smart.plate.smartplate.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.entity.VehicleCertificate;

/**
 * Pièces scannées des documents administratifs. Deux temps : la pièce est d'abord déposée « en attente » (lue par l'IA pour proposer les champs),
 * puis rattachée au document quand l'agent l'enregistre. Les pièces jamais rattachées sont purgées après 24 h.
 * Les noms de fichiers sont générés (UUID) : le nom d'origine ne sert jamais à construire un chemin.
 */
@Service
@Slf4j
public class CertificateFileService {

    public record Pending(UUID uploadId, String fileName, String extension, String contentType, byte[] bytes) {}

    public record Stored(String path, String fileName, String contentType, long size, String sha256) {}

    private static final String[] EXTENSIONS = {"pdf", "png", "jpg"};

    @Value("${smartplate.storage.dir}")
    private String storageDir;

    public Pending savePending(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fichier vide ou absent");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String[] detected = DocumentService.sniff(bytes);
        if (detected == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formats acceptés : PDF, PNG ou JPEG");
        }
        UUID uploadId = UUID.randomUUID();
        String name = cleanName(file.getOriginalFilename());
        try {
            Path target = resolve("certificates/pending/" + uploadId + "." + detected[0]);
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
            Files.writeString(resolve("certificates/pending/" + uploadId + ".name"), name, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Pending(uploadId, name, detected[0], detected[1], bytes);
    }

    /** Rattache une pièce en attente au document enregistré : elle quitte le dossier « en attente ». */
    public Stored attach(UUID uploadId, UUID vehicleId, UUID certificateId) {
        for (String ext : EXTENSIONS) {
            Path pending = resolve("certificates/pending/" + uploadId + "." + ext);
            if (!Files.exists(pending)) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(pending);
                String name = "document." + ext;
                Path sidecar = resolve("certificates/pending/" + uploadId + ".name");
                if (Files.exists(sidecar)) {
                    name = Files.readString(sidecar, StandardCharsets.UTF_8);
                    Files.deleteIfExists(sidecar);
                }
                String relative = "certificates/" + vehicleId + "/" + certificateId + "." + ext;
                Path target = resolve(relative);
                Files.createDirectories(target.getParent());
                Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
                String[] detected = DocumentService.sniff(bytes);
                return new Stored(relative, name, detected == null ? "application/octet-stream" : detected[1], bytes.length, sha256(bytes));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pièce jointe introuvable ou expirée : la déposer de nouveau");
    }

    public DocumentDtos.Content read(VehicleCertificate c) {
        if (c.getFilePath() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucune pièce jointe à ce document");
        }
        try {
            return new DocumentDtos.Content(c.getFileName(), c.getFileContentType(), Files.readAllBytes(resolve(c.getFilePath())));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier introuvable sur le serveur");
        }
    }

    /** Supprime les pièces en attente depuis plus longtemps que le délai donné. */
    public int purgePending(Duration olderThan) {
        Path dir = resolve("certificates/pending");
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        Instant limit = Instant.now().minus(olderThan);
        int deleted = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (Files.getLastModifiedTime(p).toInstant().isBefore(limit)) {
                    Files.deleteIfExists(p);
                    deleted++;
                }
            }
        } catch (IOException e) {
            log.warn("Purge des pièces en attente impossible : {}", e.toString());
        }
        return deleted;
    }

    /** Résout un chemin relatif dans le dossier de stockage et refuse toute sortie de ce dossier. */
    private Path resolve(String relative) {
        Path base = Path.of(storageDir).toAbsolutePath().normalize();
        Path target = base.resolve(relative).normalize();
        if (!target.startsWith(base)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chemin de stockage invalide");
        }
        return target;
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) {
            return "document";
        }
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
