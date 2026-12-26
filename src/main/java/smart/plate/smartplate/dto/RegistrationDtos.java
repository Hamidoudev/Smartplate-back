package smart.plate.smartplate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import smart.plate.smartplate.enums.PrevalidationResult;
import smart.plate.smartplate.enums.RegistrationChannel;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.enums.RegistrationType;

public final class RegistrationDtos {

    private RegistrationDtos() {}

    /** type est facultatif : FIRST_REGISTRATION par défaut. */
    public record CreateRequest(@NotNull UUID vehicleId, RegistrationType type) {}

    public record ReasonRequest(@NotBlank String reason) {}

    public record Response(
            UUID id,
            UUID vehicleId,
            String vin,
            String brand,
            String model,
            String ownerName,
            RegistrationType type,
            RegistrationChannel channel,
            RegistrationStatus status,
            PrevalidationResult prevalidationResult,
            String registrationNumber,
            String decisionReason,
            Instant submittedAt,
            Instant decidedAt,
            Instant createdAt) {}
}
