package smart.plate.smartplate.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.entity.Plate;
import smart.plate.smartplate.entity.Registration;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.PlateStatus;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.util.QrTokenCodec;

/** Émission, perte, révocation et remplacement des plaques ; génération du QR code. */
@Service
@RequiredArgsConstructor
public class PlateService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int QR_SIZE = 360;

    private final PlateRepository plateRepository;
    private final UserRepository userRepository;
    private final QrTokenCodec codec;
    private final QrImageService qrImage;
    private final AuditService audit;
    private final CertificateService certificateService;

    @Value("${smartplate.public-base-url}")
    private String publicBaseUrl;

    // ------------------------------------------------------------------ émission (appelée à l'approbation d'un dossier)

    @Transactional
    public Plate issueFor(Vehicle vehicle, Registration registration, String plateNumber, UUID actorId) {
        Plate p = newPlate(vehicle, registration, plateNumber);
        plateRepository.save(p);
        audit.record(actorId, "PLATE_ISSUED", "PLATE", p.getId().toString(), "SUCCESS", "plate=" + plateNumber);
        certificateService.ensureRegistrationCertificate(vehicle, plateNumber, actorId);   // carte grise numérique, une seule fois
        return p;
    }

    private Plate newPlate(Vehicle vehicle, Registration registration, String plateNumber) {
        Plate p = new Plate();
        p.setVehicle(vehicle);
        p.setRegistration(registration);
        p.setPlateNumber(plateNumber);
        p.setStatus(PlateStatus.ACTIVE);
        p.setTokenId(randomTokenId());
        p.setNfcReference(randomNfcReference());
        return p;
    }

    // ------------------------------------------------------------------ propriétaire

    @Transactional(readOnly = true)
    public List<PlateDtos.Response> listMine(String ownerEmail) {
        return plateRepository.findByVehicle_Owner_User_EmailIgnoreCaseOrderByIssuedAtDesc(ownerEmail).stream()
                .map(p -> toResponse(p, false)).toList();
    }

    @Transactional(readOnly = true)
    public byte[] qrAsOwner(UUID plateId, String ownerEmail) {
        return qr(loadOwned(plateId, ownerEmail));
    }

    @Transactional
    public PlateDtos.Response reportLost(UUID plateId, String ownerEmail) {
        Plate p = loadOwned(plateId, ownerEmail);
        if (p.getStatus() != PlateStatus.ACTIVE) {
            throw conflict("Seule une plaque active peut être déclarée perdue");
        }
        UUID actor = userByEmail(ownerEmail).getId();
        changeStatus(p, PlateStatus.LOST, "Déclarée perdue par le propriétaire", actor);
        audit.record(actor, "PLATE_LOST_REPORTED", "PLATE", p.getId().toString(), "SUCCESS", null);
        return toResponse(p, false);
    }

    // ------------------------------------------------------------------ agent administratif

    @Transactional(readOnly = true)
    public List<PlateDtos.Response> search(String q) {
        List<Plate> plates = (q == null || q.isBlank())
                ? plateRepository.findTop100ByOrderByIssuedAtDesc()
                : plateRepository.search(q.trim(), PageRequest.of(0, 100));
        return plates.stream().map(p -> toResponse(p, true)).toList();
    }

    @Transactional(readOnly = true)
    public byte[] qrAsAgent(UUID plateId) {
        return qr(load(plateId));
    }

    @Transactional
    public PlateDtos.Response revoke(UUID plateId, String agentEmail, String reason) {
        Plate p = load(plateId);
        if (p.getStatus() != PlateStatus.ACTIVE) {
            throw conflict("Seule une plaque active peut être révoquée");
        }
        UUID actor = userByEmail(agentEmail).getId();
        changeStatus(p, PlateStatus.REVOKED, reason, actor);
        audit.record(actor, "PLATE_REVOKED", "PLATE", p.getId().toString(), "SUCCESS", reason);
        return toResponse(p, true);
    }

    /** Remplace une plaque active ou perdue : l'ancienne passe en REPLACED, une nouvelle plaque (nouveau QR/NFC) est émise. */
    @Transactional
    public PlateDtos.Response reissue(UUID plateId, String agentEmail, String reason) {
        Plate old = load(plateId);
        if (old.getStatus() != PlateStatus.ACTIVE && old.getStatus() != PlateStatus.LOST) {
            throw conflict("Une plaque révoquée ou déjà remplacée ne peut pas être réémise");
        }
        UUID actor = userByEmail(agentEmail).getId();
        changeStatus(old, PlateStatus.REPLACED, reason, actor);
        plateRepository.saveAndFlush(old);   // libère la place de "plaque active" avant d'insérer la nouvelle

        Plate fresh = newPlate(old.getVehicle(), old.getRegistration(), old.getPlateNumber());
        plateRepository.save(fresh);
        audit.record(actor, "PLATE_REISSUED", "PLATE", fresh.getId().toString(), "SUCCESS",
                "replaces=" + old.getId() + (reason == null ? "" : " reason=" + reason));
        return toResponse(fresh, true);
    }

    // ------------------------------------------------------------------ interne

    private void changeStatus(Plate p, PlateStatus status, String reason, UUID actor) {
        p.setStatus(status);
        p.setStatusReason(reason);
        p.setStatusChangedAt(Instant.now());
        p.setStatusChangedBy(actor);
    }

    private byte[] qr(Plate p) {
        return qrImage.png(verifyUrl(p), QR_SIZE);
    }

    String verifyUrl(Plate p) {
        String base = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
        return base + "/verify/" + codec.sign(p.getTokenId());
    }

    private PlateDtos.Response toResponse(Plate p, boolean forAgent) {
        Vehicle v = p.getVehicle();
        return new PlateDtos.Response(p.getId(), p.getPlateNumber(), p.getStatus(), v.getId(), v.getBrand(),
                v.getModel(), v.getVin(), v.getOwner().fullName(), p.getIssuedAt(), p.getStatusReason(),
                verifyUrl(p), forAgent ? p.getNfcReference() : null);
    }

    private Plate load(UUID id) {
        return plateRepository.findById(id).orElseThrow(this::notFound);
    }

    private Plate loadOwned(UUID id, String ownerEmail) {
        Plate p = load(id);
        UserAccount account = p.getVehicle().getOwner().getUser();
        if (account == null || !account.getEmail().equalsIgnoreCase(ownerEmail)) {
            throw notFound();
        }
        return p;
    }

    private UserAccount userByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private static String randomTokenId() {
        byte[] b = new byte[16];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String randomNfcReference() {
        byte[] b = new byte[8];
        RANDOM.nextBytes(b);
        return HexFormat.of().withUpperCase().formatHex(b);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
