package com.krikbuzz.live.security;

import com.krikbuzz.live.config.AdminProperties;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Provisions an initial ADMIN account when ADMIN_EMAIL and ADMIN_PASSWORD are explicitly configured.
 * Idempotent across restarts and never promotes an existing FAN account.
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final AdminProperties adminProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminInitializer(
            AdminProperties adminProperties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.adminProperties = adminProperties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = adminProperties.email();
        String password = adminProperties.password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String name = (adminProperties.name() != null && !adminProperties.name().isBlank())
                ? adminProperties.name().trim()
                : "Administrator";

        AuthService.validatePassword(password);

        Optional<User> existing = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent()) {
            if (existing.get().getRole() != UserRole.ADMIN) {
                log.warn("Admin provisioning skipped: an existing non-admin account conflicts with the configured admin email");
            }
            return;
        }

        User admin = new User(
                UUID.randomUUID(),
                name,
                normalizedEmail,
                passwordEncoder.encode(password),
                UserRole.ADMIN
        );
        try {
            userRepository.saveAndFlush(admin);
            log.info("Provisioned initial ADMIN account");
        } catch (DataIntegrityViolationException ex) {
            log.info("Initial ADMIN account already provisioned by another instance");
        }
    }
}
