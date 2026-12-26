package smart.plate.smartplate.dto;

import smart.plate.smartplate.enums.AccessAction;
import smart.plate.smartplate.enums.AccessRequestStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class AccessDtos {

    private AccessDtos() {}

    public record CreateRequest(
            @NotBlank String plateNumber,
            @NotBlank @Size(min = 10, max = 1000) String purpose,
            @Min(15) int durationMinutes) {}

    /** Durée facultative : par défaut, celle demandée par l'agent (bornée par le maximum autorisé). */
    public record DecisionRequest(String note, Integer durationMinutes) {}

    public record RejectRequest(@NotBlank String note) {}

    public record RevokeRequest(@NotBlank String reason) {}

    public record RequestResponse(
            UUID id,
            UUID vehicleId,
            String plateNumber,
            String vehicleLabel,
            String requesterName,
            String purpose,
            int requestedMinutes,
            AccessRequestStatus status,
            String decisionNote,
            String decidedByName,
            Instant createdAt,
            Instant decidedAt,
            Instant validUntil) {}

    public record GrantResponse(
            UUID id,
            UUID vehicleId,
            String plateNumber,
            String vehicleLabel,
            String granteeName,
            Instant validFrom,
            Instant validUntil,
            Instant revokedAt,
            String revokeReason,
            boolean active) {}

    public record LogEntry(
            UUID id,
            Instant createdAt,
            String userName,
            AccessAction action,
            String plateNumber,
            String vehicleLabel,
            boolean viaGrant) {}
}
