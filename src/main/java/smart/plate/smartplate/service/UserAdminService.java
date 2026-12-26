package smart.plate.smartplate.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.UserAdminDtos;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.enums.RoleName;
import smart.plate.smartplate.repository.RoleRepository;
import smart.plate.smartplate.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<UserAdminDtos.Response> list() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "fullName")).stream()
                .map(UserAdminDtos.Response::from)
                .toList();
    }

    /** Crée un compte du personnel (les propriétaires s'inscrivent eux-mêmes). */
    @Transactional
    public UserAdminDtos.Response createStaff(String adminEmail, UserAdminDtos.CreateStaffRequest req) {
        if (req.role() == RoleName.OWNER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les propriétaires créent leur compte via l'inscription");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }

        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.getRoles().add(roleRepository.findByName(req.role()).orElseThrow());
        userRepository.save(user);

        audit.record(actorId(adminEmail), "STAFF_CREATED", "USER", user.getId().toString(), "SUCCESS",
                "role=" + req.role());
        return UserAdminDtos.Response.from(user);
    }

    @Transactional
    public UserAdminDtos.Response setEnabled(String adminEmail, UUID id, boolean enabled) {
        UserAccount user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (!enabled && user.getEmail().equalsIgnoreCase(adminEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous ne pouvez pas désactiver votre propre compte");
        }
        user.setEnabled(enabled);
        audit.record(actorId(adminEmail), enabled ? "USER_ENABLED" : "USER_DISABLED", "USER",
                user.getId().toString(), "SUCCESS", null);
        return UserAdminDtos.Response.from(user);
    }

    private UUID actorId(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }
}
