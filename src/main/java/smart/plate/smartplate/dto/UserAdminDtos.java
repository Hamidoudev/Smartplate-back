package smart.plate.smartplate.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.enums.RoleName;

public final class UserAdminDtos {

    private UserAdminDtos() {}

    public record CreateStaffRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank String fullName,
            @NotNull RoleName role) {}

    public record EnabledRequest(boolean enabled) {}

    public record Response(UUID id, String email, String fullName, List<String> roles,
                           boolean enabled, Instant createdAt) {

        public static Response from(UserAccount u) {
            return new Response(u.getId(), u.getEmail(), u.getFullName(),
                    u.getRoles().stream().map(r -> r.getName().name()).sorted().toList(),
                    u.isEnabled(), u.getCreatedAt());
        }
    }
}
