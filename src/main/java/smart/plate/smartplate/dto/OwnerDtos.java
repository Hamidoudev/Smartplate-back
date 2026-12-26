package smart.plate.smartplate.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.UUID;
import smart.plate.smartplate.entity.Owner;

public final class OwnerDtos {

    private OwnerDtos() {}

    public record CreateRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            String phone,
            String address) {}

    public record Response(
            UUID id,
            String firstName,
            String lastName,
            String phone,
            String address,
            boolean hasAccount,
            Instant createdAt) {

        public static Response from(Owner o) {
            return new Response(o.getId(), o.getFirstName(), o.getLastName(), o.getPhone(), o.getAddress(),
                    o.getUser() != null, o.getCreatedAt());
        }
    }
}
