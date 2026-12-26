package smart.plate.smartplate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import smart.plate.smartplate.enums.CertificateStatus;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.ComplianceLevel;

public final class CertificateDtos {

    private CertificateDtos() {}

    public record Request(
            @NotNull CertificateType type,
            @Size(max = 80) String number,
            @Size(max = 160) String issuer,
            LocalDate issuedOn,
            LocalDate validFrom,
            LocalDate validUntil,
            @PositiveOrZero Long amountXof,
            @Size(max = 500) String notes,
            /** Pièce scannée déjà déposée (résultat de /scan) à rattacher au document. Facultatif. */
            UUID uploadId) {}

    public record RevokeRequest(@NotBlank @Size(max = 300) String reason) {}

    /** Un document avec tout son détail (propriétaire, agents). id nul : document exigé mais jamais enregistré (statut MISSING). */
    public record Item(
            UUID id,
            CertificateType type,
            CertificateStatus status,
            String number,
            String issuer,
            LocalDate issuedOn,
            LocalDate validFrom,
            LocalDate validUntil,
            Long daysLeft,
            Long amountXof,
            String notes,
            String revokedReason,
            boolean hasFile,
            String fileName) {}

    /** Valeurs proposées par la lecture automatique d'une pièce scannée. */
    public record Suggestion(CertificateType type, String number, String issuer, LocalDate issuedOn, LocalDate validFrom,
                             LocalDate validUntil, Long amountXof) {}

    /**
     * Résultat de la lecture d'une pièce scannée. uploadId identifie la pièce déposée en attente : à renvoyer à l'enregistrement pour la rattacher.
     * aiAvailable = false : le service IA n'a pas répondu, la saisie reste possible à la main.
     */
    public record ScanResult(UUID uploadId, String fileName, boolean aiAvailable, String detectedType,
                             CertificateType certificateType, Boolean readable, Suggestion suggestion, List<String> warnings) {}

    /** Ce que voit n'importe qui en scannant le QR : type, statut et échéance, sans numéro ni émetteur ni montant. */
    public record PublicItem(CertificateType type, CertificateStatus status, LocalDate validUntil, Long daysLeft) {}

    /** Dossier administratif complet : documents en cours par type, puis historique (anciens documents et renouvelés). */
    public record VehicleFile(UUID vehicleId, ComplianceLevel compliance, List<Item> current, List<Item> history) {}

    /** Échéance à surveiller côté administration. */
    public record ExpiringItem(UUID vehicleId, String vehicleLabel, String vin, String ownerName, CertificateType type,
                               CertificateStatus status, LocalDate validUntil, Long daysLeft) {}
}
