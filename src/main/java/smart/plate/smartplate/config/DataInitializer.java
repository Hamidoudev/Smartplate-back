package smart.plate.smartplate.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import smart.plate.smartplate.entity.Role;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.enums.RoleName;
import smart.plate.smartplate.repository.RoleRepository;
import smart.plate.smartplate.repository.UserRepository;

/**
 * Crée au démarrage : le compte administrateur (BOOTSTRAP_ADMIN_*) et, si smartplate.demo.accounts=true, deux comptes de
 * démonstration (agent administratif et agent de contrôle) pour tester sans passer par l'écran « Utilisateurs ».
 * Les comptes existants ne sont jamais modifiés. Mettre DEMO_ACCOUNTS=false hors développement.
 */
@Component
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean demoAccounts;

    public DataInitializer(UserRepository userRepository,
                           RoleRepository roleRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${smartplate.bootstrap.admin-email:}") String adminEmail,
                           @Value("${smartplate.bootstrap.admin-password:}") String adminPassword,
                           @Value("${smartplate.demo.accounts:false}") boolean demoAccounts) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demoAccounts = demoAccounts;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!adminEmail.isBlank() && !adminPassword.isBlank()) {
            createIfMissing(adminEmail, adminPassword, "Administrateur", RoleName.ADMIN, RoleName.ADMIN_AGENT);
        }
        if (demoAccounts) {
            createIfMissing("agent@smartplate.ml", "Agent!2026", "Agent administratif (démo)", RoleName.ADMIN_AGENT);
            createIfMissing("controle@smartplate.ml", "Controle!2026", "Agent de contrôle (démo)", RoleName.CONTROL_AGENT);
        }
    }

    private void createIfMissing(String rawEmail, String password, String fullName, RoleName... roles) {
        String email = rawEmail.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName);
        for (RoleName name : roles) {
            Role role = roleRepository.findByName(name).orElseThrow();
            user.getRoles().add(role);
        }
        userRepository.save(user);
        log.info("Compte créé : {} ({})", email, fullName);
    }
}
