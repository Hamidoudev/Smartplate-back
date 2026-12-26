package smart.plate.smartplate.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.dto.PlateDtos.AgentResult;
import smart.plate.smartplate.dto.PlateDtos.PublicResult;
import smart.plate.smartplate.dto.PlateDtos.VerificationState;
import smart.plate.smartplate.entity.Plate;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.PlateStatus;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.util.QrTokenCodec;

/**
 * Vérification d'une plaque par QR code, référence NFC (simulée) ou numéro.
 * Version publique : minimale. Version agent : détaillée, et chaque consultation est journalisée.
 */
@Service
@RequiredArgsConstructor
public class VerificationService {

    private final PlateRepository plateRepository;
    private final UserRepository userRepository;
    private final QrTokenCodec codec;
    private final AuditService audit;
    private final CertificateService certificateService;

    @Transactional(readOnly = true)
    public PublicResult verifyPublic(String tokenOrUrl) {
        Optional<Plate> plate = byToken(tokenOrUrl);
        if (plate.isEmpty()) {
            return new PublicResult(VerificationState.INVALID, null, null, null, null, null, null, null, null, List.of());
        }
        Plate p = plate.get();
        Vehicle v = p.getVehicle();
        CertificateService.Computed docs = certificateService.forScan(v.getId());
        return new PublicResult(stateOf(p), p.getPlateNumber(), v.getBrand(), v.getModel(), v.getColor(),
                v.getManufactureYear(), v.getCategory(), initials(v), docs.level(), certificateService.publicItems(docs));
    }

    @Transactional
    public AgentResult verifyAsAgent(String agentEmail, String method, String value) {
        UUID agentId = userRepository.findByEmailIgnoreCase(agentEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
        String m = method == null ? "" : method.trim().toUpperCase(Locale.ROOT);

        Optional<Plate> found = switch (m) {
            case "QR" -> byToken(value);
            case "NFC" -> plateRepository.findByNfcReference(value.trim().replace(":", "").replace(" ", "").toUpperCase(Locale.ROOT));
            case "PLATE" -> byNumber(value);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Méthode inconnue : QR, NFC ou PLATE attendu");
        };

        if (found.isEmpty()) {
            audit.record(agentId, "PLATE_VERIFIED", "PLATE", null, "FAILURE", "method=" + m + " result=INVALID");
            return new AgentResult(VerificationState.INVALID, m, null, null, null, null, List.of());
        }

        Plate p = found.get();
        Vehicle v = p.getVehicle();
        VerificationState state = stateOf(p);
        audit.record(agentId, "PLATE_VERIFIED", "PLATE", p.getId().toString(), "SUCCESS",
                "method=" + m + " result=" + state);

        CertificateService.Computed docs = certificateService.forScan(v.getId());
        return new AgentResult(state, m,
                new PlateDtos.PlateInfo(p.getId(), p.getPlateNumber(), p.getStatus(), p.getIssuedAt()),
                new PlateDtos.VehicleInfo(v.getId(), v.getBrand(), v.getModel(), v.getCategory(), v.getColor(),
                        v.getManufactureYear(), v.getVin(), v.getStatus()),
                v.getOwner().fullName(), docs.level(), docs.current());
    }

    private Optional<Plate> byToken(String tokenOrUrl) {
        return codec.verify(QrTokenCodec.extractToken(tokenOrUrl)).flatMap(plateRepository::findByTokenId);
    }

    /** Plusieurs plaques peuvent porter le même numéro (historique) : on privilégie la plaque active. */
    private Optional<Plate> byNumber(String number) {
        List<Plate> plates = plateRepository.findByPlateNumberIgnoreCaseOrderByIssuedAtDesc(number.trim());
        return plates.stream().filter(p -> p.getStatus() == PlateStatus.ACTIVE).findFirst()
                .or(() -> plates.stream().findFirst());
    }

    private static VerificationState stateOf(Plate p) {
        return switch (p.getStatus()) {
            case ACTIVE -> VerificationState.VALID;
            case REVOKED -> VerificationState.REVOKED;
            case LOST -> VerificationState.LOST;
            case REPLACED -> VerificationState.REPLACED;
        };
    }

    /** « Amadou Traoré » devient « A. T. » : le public ne voit que les initiales. */
    private static String initials(Vehicle v) {
        String first = v.getOwner().getFirstName();
        String last = v.getOwner().getLastName();
        String a = first == null || first.isBlank() ? "" : first.trim().substring(0, 1).toUpperCase(Locale.ROOT) + ".";
        String b = last == null || last.isBlank() ? "" : last.trim().substring(0, 1).toUpperCase(Locale.ROOT) + ".";
        return (a + " " + b).trim();
    }
}
