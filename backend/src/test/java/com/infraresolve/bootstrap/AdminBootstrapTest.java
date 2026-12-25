package com.infraresolve.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminBootstrapTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    @Test
    void shouldDoNothingWhenBootstrapIsDisabled() {
        AdminBootstrap bootstrap = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                false,
                "",
                "",
                ""
        );

        bootstrap.run(new DefaultApplicationArguments());
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();
    }

    @Test
    void shouldCreateAdminOnceWithBcryptPasswordAndSkipDuplicateRuns() {
        String email = uniqueEmail("bootadmin");
        String rawPassword = "AdminPassword123!";

        AdminBootstrap bootstrap = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                true,
                "Initial Admin",
                email.toUpperCase(),
                rawPassword
        );

        bootstrap.run(new DefaultApplicationArguments());

        User admin = userRepository.findByEmail(email).orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.getDepartment()).isNull();
        assertThat(admin.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(passwordEncoder.matches(rawPassword, admin.getPasswordHash())).isTrue();

        // Running again with another email does not create a second admin
        AdminBootstrap secondRun = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                true,
                "Second Admin",
                uniqueEmail("secondboot"),
                "OtherPassword123!"
        );
        secondRun.run(new DefaultApplicationArguments());
        assertThat(userRepository.findByRole(Role.ADMIN)).hasSize(1);
    }

    @Test
    void shouldNotPromoteExistingUserOrOverwritePassword() {
        String existingEmail = uniqueEmail("student");
        String originalHash = passwordEncoder.encode("StudentPass123!");
        userRepository.saveAndFlush(
                new User("Existing Student", existingEmail, originalHash, Role.STUDENT, null)
        );

        AdminBootstrap bootstrap = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                true,
                "Admin",
                existingEmail,
                "NewAdminPass123!"
        );

        assertThatThrownBy(() -> bootstrap.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class);

        User unchanged = userRepository.findByEmail(existingEmail).orElseThrow();
        assertThat(unchanged.getRole()).isEqualTo(Role.STUDENT);
        assertThat(unchanged.getPasswordHash()).isEqualTo(originalHash);
    }

    @Test
    void shouldRejectMissingOrInvalidBootstrapCredentials() {
        AdminBootstrap missingPassword = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                true,
                "Admin",
                uniqueEmail("badboot"),
                "short"
        );

        assertThatThrownBy(() -> missingPassword.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class);

        AdminBootstrap missingEmail = new AdminBootstrap(
                userRepository,
                passwordEncoder,
                true,
                "Admin",
                "invalid-email",
                "ValidPassword123!"
        );

        assertThatThrownBy(() -> missingEmail.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class);
    }
}
