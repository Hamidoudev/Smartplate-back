package smart.plate.smartplate.service;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.client.AiServiceClient;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.dto.CertificateDtos;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.dto.CertificateDtos.ExpiringItem;
import smart.plate.smartplate.dto.CertificateDtos.Item;
import smart.plate.smartplate.dto.CertificateDtos.PublicItem;
import smart.plate.smartplate.dto.CertificateDtos.VehicleFile;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.entity.VehicleCertificate;
import smart.plate.smartplate.enums.CertificateStatus;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.ComplianceLevel;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.repository.VehicleCertificateRepository;
import smart.plate.smartplate.repository.VehicleRepository;
import smart.plate.smartplate.util.CertificateRules;

/**
 * Documents administratifs d'un véhicule : enregistrement par les agents, consultation par le propriétaire, les agents et (en version
 * réduite) le public via le QR code. Les statuts sont calculés à la lecture à partir des dates : rien à mettre à jour chaque jour.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CertificateService {

    private final VehicleCertificateRepository repository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final AuditService audit;
    private final CertificateFileService files;
    private final AiServiceClient aiClient;

    private static LocalDate today() {
        return LocalDate.now(ZoneOffset.UTC);   // le Mali est à UTC+0
    }

    /** Calcul commun : document en cours de chaque type, historique, situation globale. */
    record Computed(List<Item> current, List<Item> history, ComplianceLevel level) {}

    // ------------------------------------------------------------------ consultation

    @Transactional(readOnly = true)
    public VehicleFile fileForOwner(String ownerEmail, UUID vehicleId) {
        Vehicle v = vehicleRepository.findById(vehicleId)
                .filter(x -> x.getOwner().getUser() != null && ownerEmail.equalsIgnoreCase(x.getOwner().getUser().getEmail()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
        return toFile(v);
    }

    @Transactional(readOnly = true)
    public VehicleFile fileForAgent(UUID vehicleId) {
        return toFile(vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable")));
    }

    private VehicleFile toFile(Vehicle v) {
        Computed c = compute(v.getId());
        return new VehicleFile(v.getId(), c.level(), c.current(), c.history());
    }

    /** Pour le résultat d'un scan agent : documents en cours (détail complet) et situation globale. */
    @Transactional(readOnly = true)
    public Computed forScan(UUID vehicleId) {
        return compute(vehicleId);
    }

    /** Pour le résultat d'un scan public : types, statuts et échéances seulement. */
    public List<PublicItem> publicItems(Computed c) {
        return c.current().stream().map(i -> new PublicItem(i.type(), i.status(), i.validUntil(), i.daysLeft())).toList();
    }

    Computed compute(UUID vehicleId) {
        LocalDate today = today();
        List<VehicleCertificate> all = repository.findByVehicleIdOrderByCreatedAtDesc(vehicleId);
        Map<CertificateType, List<VehicleCertificate>> byType = all.stream()
                .collect(Collectors.groupingBy(VehicleCertificate::getType, () -> new EnumMap<>(CertificateType.class), Collectors.toList()));

        List<Item> current = new ArrayList<>();
        List<Item> history = new ArrayList<>();
        Map<CertificateType, CertificateStatus> statuses = new LinkedHashMap<>();

        for (CertificateType type : CertificateType.values()) {
            List<VehicleCertificate> certs = byType.getOrDefault(type, List.of());
            VehicleCertificate picked = CertificateRules.pickCurrent(certs, c -> statusOf(c, today),
                    VehicleCertificate::getValidUntil, VehicleCertificate::getCreatedAt).orElse(null);
            if (picked == null) {
                if (CertificateRules.REQUIRED.contains(type)) {
                    current.add(missing(type));
                }
                continue;
            }
            Item item = toItem(picked, today);
            current.add(item);
            statuses.put(type, item.status());
            certs.stream().filter(c -> c != picked).map(c -> toItem(c, today)).forEach(history::add);
        }
        history.sort(Comparator.comparing((Item i) -> i.validUntil() == null ? LocalDate.MAX : i.validUntil()).reversed());
        return new Computed(current, history, CertificateRules.level(statuses));
    }

    // ------------------------------------------------------------------ enregistrement (agents)

    @Transactional
    public Item record(String agentEmail, UUID vehicleId, CertificateDtos.Request req) {
        UUID actor = actorId(agentEmail);
        if (req.type() == CertificateType.REGISTRATION_CERTIFICATE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La carte grise est émise automatiquement à l'approbation du dossier d'immatriculation");
        }
        if (CertificateRules.requiresExpiry(req.type()) && req.validUntil() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de fin de validité est obligatoire pour ce type de document");
        }
        if (req.validFrom() != null && req.validUntil() != null && req.validUntil().isBefore(req.validFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de fin précède la date de début");
        }
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));

        VehicleCertificate c = new VehicleCertificate();
        c.setVehicle(vehicle);
        c.setType(req.type());
        c.setNumber(blankToNull(req.number()));
        c.setIssuer(blankToNull(req.issuer()));
        c.setIssuedOn(req.issuedOn());
        c.setValidFrom(req.validFrom());
        c.setValidUntil(req.validUntil());
        c.setAmountXof(req.amountXof());
        c.setNotes(blankToNull(req.notes()));
        c.setCreatedBy(actor);
        repository.save(c);
        if (req.uploadId() != null) {
            CertificateFileService.Stored stored = files.attach(req.uploadId(), vehicleId, c.getId());   // échoue (et annule tout) si la pièce a expiré
            c.setFilePath(stored.path());
            c.setFileName(stored.fileName());
            c.setFileContentType(stored.contentType());
            c.setFileSize(stored.size());
            c.setFileSha256(stored.sha256());
        }
        audit.record(actor, "CERTIFICATE_RECORDED", "VEHICLE_CERTIFICATE", c.getId().toString(), "SUCCESS",
                "vehicle=" + vehicleId + " type=" + req.type() + (req.uploadId() != null ? " file=attached" : ""));
        return toItem(c, today());
    }

    @Transactional
    public Item revoke(String agentEmail, UUID certificateId, String reason) {
        UUID actor = actorId(agentEmail);
        VehicleCertificate c = repository.findById(certificateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document introuvable"));
        if (c.getRevokedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Document déjà révoqué");
        }
        c.setRevokedAt(java.time.Instant.now());
        c.setRevokedReason(reason.trim());
        audit.record(actor, "CERTIFICATE_REVOKED", "VEHICLE_CERTIFICATE", c.getId().toString(), "SUCCESS", "reason=" + reason.trim());
        return toItem(c, today());
    }

    // ------------------------------------------------------------------ pièces scannées

    /**
     * Dépose une pièce scannée « en attente » et la fait lire par le service IA, qui PROPOSE les champs du document (rien n'est enregistré).
     * Sans réponse de l'IA, la pièce reste déposée et l'agent saisit les champs à la main.
     */
    public CertificateDtos.ScanResult scan(String agentEmail, UUID vehicleId, MultipartFile file, CertificateType expectedType) {
        UUID actor = actorId(agentEmail);
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
        CertificateFileService.Pending pending = files.savePending(file);
        audit.record(actor, "CERTIFICATE_SCANNED", "VEHICLE", vehicleId.toString(), "SUCCESS", "upload=" + pending.uploadId());
        try {
            AiDtos.CertificateReading r = aiClient.readCertificate(pending.bytes(), pending.fileName(), vehicle.getVin(),
                    expectedType == null ? null : expectedType.name());
            AiDtos.Suggestion s = r.suggestion();
            CertificateDtos.Suggestion suggestion = s == null ? null : new CertificateDtos.Suggestion(parseType(s.type()), s.number(),
                    s.issuer(), s.issuedOn(), s.validFrom(), s.validUntil(), s.amountXof());
            return new CertificateDtos.ScanResult(pending.uploadId(), pending.fileName(), true, r.detectedType(),
                    parseType(r.certificateType()), r.readable(), suggestion, r.warnings() == null ? List.of() : r.warnings());
        } catch (RuntimeException e) {
            log.warn("Lecture automatique de la pièce impossible : {}", e.toString());
            return new CertificateDtos.ScanResult(pending.uploadId(), pending.fileName(), false, null, null, null, null,
                    List.of("Lecture automatique indisponible (" + e.getClass().getSimpleName() + ") : saisir les informations à la main"));
        }
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Content attachmentForAgent(UUID certificateId) {
        return files.read(repository.findById(certificateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document introuvable")));
    }

    @Transactional(readOnly = true)
    public DocumentDtos.Content attachmentForOwner(String ownerEmail, UUID vehicleId, UUID certificateId) {
        vehicleRepository.findById(vehicleId)
                .filter(x -> x.getOwner().getUser() != null && ownerEmail.equalsIgnoreCase(x.getOwner().getUser().getEmail()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
        VehicleCertificate c = repository.findById(certificateId)
                .filter(x -> x.getVehicle().getId().equals(vehicleId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document introuvable"));
        return files.read(c);
    }

    private static CertificateType parseType(String name) {
        if (name == null) {
            return null;
        }
        try {
            return CertificateType.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Appelée à l'émission de la première plaque : la carte grise numérique est créée une seule fois par véhicule. */
    @Transactional
    public void ensureRegistrationCertificate(Vehicle vehicle, String plateNumber, UUID actorId) {
        if (repository.existsByVehicleIdAndType(vehicle.getId(), CertificateType.REGISTRATION_CERTIFICATE)) {
            return;
        }
        VehicleCertificate c = new VehicleCertificate();
        c.setVehicle(vehicle);
        c.setType(CertificateType.REGISTRATION_CERTIFICATE);
        c.setNumber(plateNumber);
        c.setIssuer("Mali SmartPlate : immatriculation");
        c.setIssuedOn(today());
        c.setValidFrom(today());
        c.setCreatedBy(actorId);
        repository.save(c);
        audit.record(actorId, "CERTIFICATE_RECORDED", "VEHICLE_CERTIFICATE", c.getId().toString(), "SUCCESS",
                "vehicle=" + vehicle.getId() + " type=REGISTRATION_CERTIFICATE");
    }

    // ------------------------------------------------------------------ échéances (administration)

    /** Documents en cours qui expirent d'ici {@code days} jours ou sont déjà expirés, du plus urgent au moins urgent. */
    @Transactional(readOnly = true)
    public List<ExpiringItem> expiring(int days) {
        LocalDate today = today();
        List<ExpiringItem> out = new ArrayList<>();
        for (VehicleCertificate cur : currentExpiringCertificates(days)) {
            Vehicle v = cur.getVehicle();
            out.add(new ExpiringItem(v.getId(), v.getBrand() + " " + v.getModel()
                    + (v.getManufactureYear() == null ? "" : " " + v.getManufactureYear()), v.getVin(),
                    v.getOwner().fullName(), cur.getType(), statusOf(cur, today), cur.getValidUntil(),
                    CertificateRules.daysLeft(cur.getValidUntil(), today)));
        }
        return out;
    }

    /**
     * Le document en cours de chaque véhicule et type, quand il expire d'ici {@code days} jours ou l'est déjà, trié par échéance.
     * Un document renouvelé n'y figure plus. À appeler dans une transaction (les liens véhicule et propriétaire sont chargés à la demande).
     */
    @Transactional(readOnly = true)
    public List<VehicleCertificate> currentExpiringCertificates(int days) {
        LocalDate today = today();
        int window = Math.max(1, Math.min(days, 365));
        List<VehicleCertificate> candidates = repository.findExpiringUntil(today.plusDays(window));
        List<UUID> vehicleIds = candidates.stream().map(c -> c.getVehicle().getId()).distinct().toList();
        if (vehicleIds.isEmpty()) {
            return List.of();
        }
        Map<String, List<VehicleCertificate>> groups = repository.findByVehicleIdIn(vehicleIds).stream()
                .collect(Collectors.groupingBy(c -> c.getVehicle().getId() + "|" + c.getType()));
        List<VehicleCertificate> out = new ArrayList<>();
        for (List<VehicleCertificate> group : groups.values()) {
            VehicleCertificate cur = CertificateRules.pickCurrent(group, c -> statusOf(c, today),
                    VehicleCertificate::getValidUntil, VehicleCertificate::getCreatedAt).orElse(null);
            if (cur == null || cur.getValidUntil() == null || !candidates.contains(cur)) {
                continue;
            }
            CertificateStatus s = statusOf(cur, today);
            if (s == CertificateStatus.EXPIRING_SOON || s == CertificateStatus.EXPIRED) {
                out.add(cur);
            }
        }
        out.sort(Comparator.comparing(VehicleCertificate::getValidUntil));
        return out;
    }

    // ------------------------------------------------------------------ utilitaires

    private static CertificateStatus statusOf(VehicleCertificate c, LocalDate today) {
        return CertificateRules.statusOf(c.getValidFrom(), c.getValidUntil(), c.getRevokedAt() != null, today);
    }

    private static Item toItem(VehicleCertificate c, LocalDate today) {
        return new Item(c.getId(), c.getType(), statusOf(c, today), c.getNumber(), c.getIssuer(), c.getIssuedOn(),
                c.getValidFrom(), c.getValidUntil(), CertificateRules.daysLeft(c.getValidUntil(), today),
                c.getAmountXof(), c.getNotes(), c.getRevokedReason(), c.getFilePath() != null, c.getFileName());
    }

    private static Item missing(CertificateType type) {
        return new Item(null, type, CertificateStatus.MISSING, null, null, null, null, null, null, null, null, null, false, null);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private UUID actorId(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }
}
