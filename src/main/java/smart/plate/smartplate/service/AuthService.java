package smart.plate.smartplate.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.AuthDtos;
import smart.plate.smartplate.entity.Owner;
import smart.plate.smartplate.entity.Role;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.enums.RoleName;
import smart.plate.smartplate.repository.OwnerRepository;
import smart.plate.smartplate.repository.RoleRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.security.JwtService;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OwnerRepository ownerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService audit;

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }

        Role ownerRole = roleRepository.findByName(RoleName.OWNER)
                .orElseThrow(() -> new IllegalStateException("Rôle OWNER absent de la base"));

        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.firstName().trim() + " " + req.lastName().trim());
        user.getRoles().add(ownerRole);
        userRepository.save(user);

        Owner owner = new Owner();
        owner.setUser(user);
        owner.setFirstName(req.firstName().trim());
        owner.setLastName(req.lastName().trim());
        owner.setPhone(req.phone());
        ownerRepository.save(owner);

        audit.record(user.getId(), "USER_REGISTERED", "USER", user.getId().toString(), "SUCCESS", null);
        return tokenFor(user);
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, req.password()));
        } catch (AuthenticationException e) {
            audit.record(null, "LOGIN", "USER", null, "FAILURE", email);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));
        audit.record(user.getId(), "LOGIN", "USER", user.getId().toString(), "SUCCESS", null);
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserInfo me(String email) {
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return new AuthDtos.UserInfo(user.getEmail(), user.getFullName(), roleNames(user));
    }

    private AuthDtos.AuthResponse tokenFor(UserAccount user) {
        List<String> roles = roleNames(user);
        return new AuthDtos.AuthResponse(jwtService.generate(user.getEmail(), roles), "Bearer", user.getEmail(), roles);
    }

    private List<String> roleNames(UserAccount user) {
        return user.getRoles().stream().map(r -> r.getName().name()).sorted().toList();
    }
}
