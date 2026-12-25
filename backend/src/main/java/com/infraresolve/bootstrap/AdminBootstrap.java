package com.infraresolve.bootstrap;

import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final Pattern SIMPLE_EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin-bootstrap.enabled:false}") boolean enabled,
            @Value("${app.admin-bootstrap.name:}") String adminName,
            @Value("${app.admin-bootstrap.email:}") String adminEmail,
            @Value("${app.admin-bootstrap.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }

        if (adminName == null || adminName.trim().isEmpty()) {
            throw new IllegalStateException("ADMIN_NAME is required when admin bootstrap is enabled");
        }
        String trimmedName = adminName.trim();
        if (trimmedName.length() > 100) {
            throw new IllegalStateException("ADMIN_NAME must not exceed 100 characters");
        }

        if (adminEmail == null || adminEmail.trim().isEmpty()) {
            throw new IllegalStateException("ADMIN_EMAIL is required when admin bootstrap is enabled");
        }
        String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.length() > 254 || !SIMPLE_EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new IllegalStateException("ADMIN_EMAIL must be a valid email address");
        }

        if (adminPassword == null || adminPassword.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least 8 characters");
        }
        if (adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("ADMIN_PASSWORD must not exceed 72 UTF-8 bytes");
        }

        if (userRepository.existsByRole(Role.ADMIN)) {
            log.info("Admin bootstrap skipped because an administrator account already exists.");
            return;
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException("Bootstrap email is already assigned to an existing account");
        }

        String encodedPassword = passwordEncoder.encode(adminPassword);
        User admin = new User(trimmedName, normalizedEmail, encodedPassword, Role.ADMIN, null);
        admin.setActive(true);
        userRepository.save(admin);
        log.info("Initial administrator account created via bootstrap for email: {}", normalizedEmail);
    }
}
