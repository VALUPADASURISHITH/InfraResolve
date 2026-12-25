package com.infraresolve.escalation;

import static org.assertj.core.api.Assertions.assertThat;

import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintPriority;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.scheduler.ComplaintEscalationScheduler;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {
        "app.escalation.enabled=true",
        "app.escalation.interval-ms=200"
})
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ComplaintEscalationSchedulerSmokeTest {

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void registerUploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload.dir", () -> tempUploadDir.toAbsolutePath().toString());
    }

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldAutomaticallyInvokeSchedulerAgainstTestDatabase() throws Exception {
        assertThat(applicationContext.getBeansOfType(ComplaintEscalationScheduler.class)).hasSize(1);

        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCategory = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = new User(
                "Smoke Student",
                "smoke-esc-student@example.com",
                passwordEncoder.encode("Password123!"),
                Role.STUDENT,
                null);
        student.setActive(true);
        student = userRepository.saveAndFlush(student);

        Complaint overdue = new Complaint(
                "Scheduler Smoke Target",
                "Overdue complaint for automatic scheduler verification",
                "Block C",
                student,
                powerCategory,
                electrical,
                "complaints/before/" + UUID.randomUUID() + ".jpg");
        overdue.setStatus(ComplaintStatus.ASSIGNED);
        overdue.setPriority(ComplaintPriority.MEDIUM);
        overdue = complaintRepository.saveAndFlush(overdue);

        Instant overdueCreatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS).minus(Duration.ofHours(49));
        jdbcTemplate.update(
                "UPDATE complaints SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(overdueCreatedAt),
                overdue.getId());

        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        Complaint escalated = null;
        while (Instant.now().isBefore(deadline)) {
            Complaint current = complaintRepository.findById(overdue.getId()).orElseThrow();
            if (current.getEscalatedAt() != null) {
                escalated = current;
                break;
            }
            Thread.sleep(100);
        }

        assertThat(escalated).isNotNull();
        assertThat(escalated.getStatus()).isEqualTo(ComplaintStatus.ASSIGNED);

        List<ComplaintHistory> history = complaintHistoryRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(overdue.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getAction()).isEqualTo(ComplaintAction.ESCALATED);
        assertThat(history.get(0).getActor()).isNull();
    }
}
