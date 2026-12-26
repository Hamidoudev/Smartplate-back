package smart.plate.smartplate.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import smart.plate.smartplate.enums.ComplianceLevel;
import smart.plate.smartplate.enums.PlateStatus;
import smart.plate.smartplate.enums.VehicleStatus;

public final class PlateDtos {

    private PlateDtos() {}

    public record Response(
            UUID id,
            String plateNumber,
            PlateStatus status,
            UUID vehicleId,
            String brand,
            String model,
            String vin,
            String ownerName,
            Instant issuedAt,
            String statusReason,
            String verifyUrl,
            String nfcReference) {}

    public record ReasonRequest(@NotBlank String reason) {}

    // ----- vérification -----

    public enum VerificationState { VALID, REVOKED, LOST, REPLACED, INVALID }

    /**
     * Ce que voit n'importe qui en scannant le QR : le véhicule, son état et ses documents (type, statut, échéance).
     * Ni VIN, ni numéros de documents, ni identité du propriétaire (initiales seulement).
     */
    public record PublicResult(VerificationState state, String plateNumber, String brand, String model, String color,
                               Integer year, String category, String ownerInitials, ComplianceLevel compliance,
                               List<CertificateDtos.PublicItem> documents) {}

    public record PlateInfo(UUID id, String plateNumber, PlateStatus status, Instant issuedAt) {}

    public record VehicleInfo(UUID id, String brand, String model, String category, String color,
                              Integer year, String vin, VehicleStatus status) {}

    /** Ce que voit un agent habilité : fiche complète du véhicule, identité du propriétaire et détail de chaque document. */
    public record AgentResult(VerificationState state, String method, PlateInfo plate,
                              VehicleInfo vehicle, String ownerName, ComplianceLevel compliance,
                              List<CertificateDtos.Item> documents) {}

    public record VerifyRequest(@NotBlank String method, @NotBlank String value) {}
}
