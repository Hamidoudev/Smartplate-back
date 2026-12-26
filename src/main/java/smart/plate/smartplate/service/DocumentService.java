package smart.plate.smartplate.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.entity.Document;
import smart.plate.smartplate.entity.Registration;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.enums.DocumentType;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.repository.DocumentRepository;
import smart.plate.smartplate.repository.RegistrationRepository;
import smart.plate.smartplate.repository.UserRepository;

/**
 * Dépôt, lecture et suppression des pièces d'un dossier.
 * Sécurité : le type du fichier est vérifié sur son contenu (pas sur son nom ni sur le type annoncé),
 * le fichier est stocké sous un nom généré (UUID), et les documents ne sont modifiables que tant que le dossier
 * est en brouillon ou en attente d'une action du propriétaire.
 */
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final Set<RegistrationStatus> EDITABLE =
            EnumSet.of(RegistrationStatus.DRAFT, RegistrationStatus.PENDING_OWNER_ACTION);

    private final DocumentRepository documentRepository;
    private final RegistrationRepository registrationRepository;
    private final UserRepository userRepository;
    private final AuditService audit;

    @Value("${smartplate.storage.dir}")
    private String storageDir;

    @Value("${smartplate.storage.max-documents-per-registration:15}")
    private int maxDocuments;

    // ------------------------------------------------------------------ propriétaire

    @Transactional
    public DocumentDtos.Response uploadAsOwner(UUID registrationId, String ownerEmail, DocumentType type, MultipartFile file) {
        Registration r = loadOwned(registrationId, ownerEmail);
        return upload(r, type, file, userByEmail(ownerEmail).getId());
    }

    @Transactional(readOnly = true)
    public List<DocumentDtos.Response> listAsOwner(UUID registrationId, String ownerEmail) {
        return list(loadOwned(registrationId, ownerEmail));
    }

    @Transactional
    public void deleteAsOwner(UUID registrationId, UUID documentId, String ownerEmail) {
        Registration r = loadOwned(registrationId, ownerEmail);
        delete(r, documentId, userByEmail(ownerEmail).getId());
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Content contentAsOwner(UUID registrationId, UUID documentId, String ownerEmail) {
        return content(loadOwned(registrationId, ownerEmail), documentId);
    }

    // ------------------------------------------------------------------ agent (guichet et examen)

    @Transactional
    public DocumentDtos.Response uploadAsAgent(UUID registrationId, String agentEmail, DocumentType type, MultipartFile file) {
        return upload(load(registrationId), type, file, userByEmail(agentEmail).getId());
    }

    @Transactional(readOnly = true)
    public List<DocumentDtos.Response> listAsAgent(UUID registrationId) {
        return list(load(registrationId));
    }

    @Transactional
    public void deleteAsAgent(UUID registrationId, UUID documentId, String agentEmail) {
        delete(load(registrationId), documentId, userByEmail(agentEmail).getId());
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Content contentAsAgent(UUID registrationId, UUID documentId, String agentEmail) {
        Registration r = load(registrationId);
        audit.record(userByEmail(agentEmail).getId(), "DOCUMENT_VIEWED", "DOCUMENT", documentId.toString(), "SUCCESS", null);
        return content(r, documentId);
    }

    // ------------------------------------------------------------------ service IA

    /** Documents d'un dossier avec leur contenu, dans un ordre stable (celui du dépôt). */
    @Transactional(readOnly = true)
    public List<DocumentDtos.StoredFile> filesFor(UUID registrationId) {
        return documentRepository.findByRegistration_IdOrderByUploadedAtAsc(registrationId).stream()
                .map(d -> new DocumentDtos.StoredFile(d.getId(), d.getType(), d.getOriginalFilename(), read(d)))
                .toList();
    }

    // ------------------------------------------------------------------ interne

    private DocumentDtos.Response upload(Registration r, DocumentType type, MultipartFile file, UUID actorId) {
        assertEditable(r);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fichier vide ou absent");
        }
        if (documentRepository.countByRegistration_Id(r.getId()) >= maxDocuments) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nombre maximal de documents atteint pour ce dossier");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        String[] detected = sniff(bytes);   // {extension, content-type}
        if (detected == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formats acceptés : PDF, PNG ou JPEG");
        }

        String hash = sha256(bytes);
        if (documentRepository.existsByRegistration_IdAndSha256(r.getId(), hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce fichier a déjà été déposé sur ce dossier");
        }

        // Nom généré : on n'utilise jamais le nom d'origine pour construire un chemin
        String relative = r.getId() + "/" + UUID.randomUUID() + "." + detected[0];
        Path target = resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        Document d = new Document();
        d.setRegistration(r);
        d.setType(type == null ? DocumentType.OTHER : type);
        d.setOriginalFilename(safeName(file.getOriginalFilename()));
        d.setContentType(detected[1]);
        d.setSizeBytes(bytes.length);
        d.setSha256(hash);
        d.setStoragePath(relative);
        d.setUploadedBy(actorId);
        documentRepository.save(d);

        audit.record(actorId, "DOCUMENT_UPLOADED", "DOCUMENT", d.getId().toString(), "SUCCESS",
                "registration=" + r.getId() + " type=" + d.getType());
        return DocumentDtos.Response.from(d);
    }

    private List<DocumentDtos.Response> list(Registration r) {
        return documentRepository.findByRegistration_IdOrderByUploadedAtAsc(r.getId()).stream()
                .map(DocumentDtos.Response::from).toList();
    }

    private void delete(Registration r, UUID documentId, UUID actorId) {
        assertEditable(r);
        Document d = find(r, documentId);
        try {
            Files.deleteIfExists(resolve(d.getStoragePath()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        documentRepository.delete(d);
        audit.record(actorId, "DOCUMENT_DELETED", "DOCUMENT", documentId.toString(), "SUCCESS", null);
    }

    private DocumentDtos.Content content(Registration r, UUID documentId) {
        Document d = find(r, documentId);
        return new DocumentDtos.Content(d.getOriginalFilename(), d.getContentType(), read(d));
    }

    private Document find(Registration r, UUID documentId) {
        Document d = documentRepository.findById(documentId).orElseThrow(this::notFound);
        if (!d.getRegistration().getId().equals(r.getId())) {
            throw notFound();
        }
        return d;
    }

    private byte[] read(Document d) {
        try {
            return Files.readAllBytes(resolve(d.getStoragePath()));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier introuvable sur le serveur");
        }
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

    private void assertEditable(Registration r) {
        if (!EDITABLE.contains(r.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Les documents ne peuvent plus être modifiés dans l'état actuel du dossier");
        }
    }

    /** Reconnaît PDF, PNG et JPEG d'après leurs premiers octets. */
    static String[] sniff(byte[] b) {
        if (b.length >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return new String[] {"pdf", "application/pdf"};
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return new String[] {"png", "image/png"};
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new String[] {"jpg", "image/jpeg"};
        }
        return null;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String safeName(String name) {
        if (name == null || name.isBlank()) return "document";
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private Registration load(UUID id) {
        return registrationRepository.findById(id).orElseThrow(this::notFound);
    }

    private Registration loadOwned(UUID id, String ownerEmail) {
        Registration r = load(id);
        UserAccount account = r.getVehicle().getOwner().getUser();
        if (account == null || !account.getEmail().equalsIgnoreCase(ownerEmail)) {
            throw notFound();
        }
        return r;
    }

    private UserAccount userByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }
}
