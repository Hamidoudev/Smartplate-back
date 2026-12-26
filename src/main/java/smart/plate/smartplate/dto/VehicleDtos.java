package smart.plate.smartplate.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.VehicleStatus;

public final class VehicleDtos {

    private VehicleDtos() {}

    /** ownerId : obligatoire pour un agent au guichet, ignoré pour un propriétaire (c'est son compte). */
    public record Request(
            @NotBlank String brand,
            @NotBlank String model,
            String category,
            String color,
            @Min(1900) @Max(2100) Integer manufactureYear,
            @NotBlank @Size(min = 3, max = 32) String vin,
            UUID ownerId) {}

    public record Response(
            UUID id,
            UUID ownerId,
            String ownerName,
            String brand,
            String model,
            String category,
            String color,
            Integer manufactureYear,
            String vin,
            VehicleStatus status,
            Instant createdAt) {

        public static Response from(Vehicle v) {
            return new Response(v.getId(), v.getOwner().getId(), v.getOwner().fullName(), v.getBrand(),
                    v.getModel(), v.getCategory(), v.getColor(), v.getManufactureYear(), v.getVin(),
                    v.getStatus(), v.getCreatedAt());
        }
    }
}
