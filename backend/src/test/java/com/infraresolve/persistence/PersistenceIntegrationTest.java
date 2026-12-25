package com.infraresolve.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.ComplaintVote;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintPriority;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.ComplaintVoteRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PersistenceIntegrationTest {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private ComplaintVoteRepository complaintVoteRepository;

    @Autowired
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Department createDepartment(String prefix) {
        return departmentRepository.saveAndFlush(
                new Department(prefix + "-" + uniqueSuffix(), "Test department")
        );
    }

    private User createUser(String prefix, Role role, Department department) {
        String email = prefix + "." + uniqueSuffix() + "@college.edu";
        return userRepository.saveAndFlush(
                new User("Test User", email, "$2a$10$testOnlyDummyHashValue1234567890", role, department)
        );
    }

    @Test
    void shouldSaveAndRetrieveDepartmentWithTimestamp() {
        Department saved = createDepartment("Dept");
        entityManager.clear();

        Department found = departmentRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getName()).isEqualTo(saved.getName());
        assertThat(found.isActive()).isTrue();
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldSaveAndRetrieveUserWithLowercaseEmailAndTimestamps() {
        Department dept = createDepartment("OfficialDept");
        String suffix = uniqueSuffix();
        User user = new User(
                "Official One",
                "  Official." + suffix + "@College.EDU  ",
                "$2a$10$testOnlyDummyHashValue1234567890",
                Role.DEPARTMENT_OFFICIAL,
                dept
        );
        User saved = userRepository.saveAndFlush(user);
        entityManager.clear();

        User found = userRepository.findByEmail("official." + suffix + "@college.edu").orElseThrow();
        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getRole()).isEqualTo(Role.DEPARTMENT_OFFICIAL);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();

        String storedRole = jdbcTemplate.queryForObject(
                "SELECT role FROM users WHERE id = ?",
                String.class,
                found.getId()
        );
        assertThat(storedRole).isEqualTo("DEPARTMENT_OFFICIAL");
    }

    @Test
    void shouldSaveAndRetrieveCategoryWithDepartment() {
        Department dept = createDepartment("CatDept");
        Category saved = categoryRepository.saveAndFlush(
                new Category("Category-" + uniqueSuffix(), "Test category", dept)
        );
        entityManager.clear();

        List<Category> byDept = categoryRepository.findByDepartmentId(dept.getId());
        assertThat(byDept).extracting(Category::getId).contains(saved.getId());
    }

    @Test
    void shouldSaveAndRetrieveComplaintWithStringEnumsAndTimestamps() {
        Department dept = createDepartment("CompDept");
        User reporter = createUser("student", Role.STUDENT, null);
        Category category = categoryRepository.saveAndFlush(
                new Category("CompCat-" + uniqueSuffix(), "Category", dept)
        );

        Complaint complaint = new Complaint(
                "Broken switchboard",
                "Sparking switchboard in Room 204",
                "Block A - Room 204",
                reporter,
                category,
                dept,
                "uploads/before/sample.jpg"
        );
        Complaint saved = complaintRepository.saveAndFlush(complaint);
        entityManager.clear();

        Complaint found = complaintRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(ComplaintStatus.REPORTED);
        assertThat(found.getPriority()).isEqualTo(ComplaintPriority.MEDIUM);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();

        String storedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM complaints WHERE id = ?",
                String.class,
                found.getId()
        );
        String storedPriority = jdbcTemplate.queryForObject(
                "SELECT priority FROM complaints WHERE id = ?",
                String.class,
                found.getId()
        );
        assertThat(storedStatus).isEqualTo("REPORTED");
        assertThat(storedPriority).isEqualTo("MEDIUM");
    }

    @Test
    void shouldRejectDuplicateEmailAddresses() {
        String email = "dup." + uniqueSuffix() + "@college.edu";
        userRepository.saveAndFlush(
                new User("User A", email, "$2a$10$testOnlyDummyHashValue1234567890", Role.STUDENT, null)
        );

        User duplicate = new User(
                "User B",
                email.toUpperCase(),
                "$2a$10$testOnlyDummyHashValue1234567890",
                Role.STAFF,
                null
        );

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectInvalidDepartmentForeignKey() {
        TransactionTemplate requiresNew = new TransactionTemplate(transactionManager);
        requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        String email = "badfk." + uniqueSuffix() + "@college.edu";
        assertThatThrownBy(() -> requiresNew.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    "INSERT INTO users (name, email, password_hash, role, department_id, active) "
                            + "VALUES (?, ?, ?, ?, ?, TRUE)",
                    "Bad FK User",
                    email,
                    "$2a$10$testOnlyDummyHashValue1234567890",
                    "DEPARTMENT_OFFICIAL",
                    99999999L
            );
        })).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectDepartmentOfficialWithoutDepartment() {
        User invalidOfficial = new User(
                "No Dept Official",
                "nodept." + uniqueSuffix() + "@college.edu",
                "$2a$10$testOnlyDummyHashValue1234567890",
                Role.DEPARTMENT_OFFICIAL,
                null
        );

        assertThatThrownBy(() -> userRepository.saveAndFlush(invalidOfficial))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldSaveComplaintVoteAndCountVotes() {
        Department dept = createDepartment("VoteDept");
        User reporter = createUser("rep", Role.STUDENT, null);
        User voter = createUser("voter", Role.STAFF, null);
        Category category = categoryRepository.saveAndFlush(
                new Category("VoteCat-" + uniqueSuffix(), "Category", dept)
        );
        Complaint complaint = complaintRepository.saveAndFlush(
                new Complaint("Water leak", "Pipe leaking", "Floor 1", reporter, category, dept, "uploads/b.jpg")
        );

        complaintVoteRepository.saveAndFlush(new ComplaintVote(complaint, voter));

        assertThat(complaintVoteRepository.existsByComplaintIdAndUserId(complaint.getId(), voter.getId())).isTrue();
        assertThat(complaintVoteRepository.countByComplaintId(complaint.getId())).isEqualTo(1L);
    }

    @Test
    void shouldRejectDuplicateComplaintVote() {
        Department dept = createDepartment("DupVoteDept");
        User reporter = createUser("rep2", Role.STUDENT, null);
        User voter = createUser("voter2", Role.STUDENT, null);
        Category category = categoryRepository.saveAndFlush(
                new Category("DupVoteCat-" + uniqueSuffix(), "Category", dept)
        );
        Complaint complaint = complaintRepository.saveAndFlush(
                new Complaint("Broken chair", "Leg broken", "Lab 2", reporter, category, dept, "uploads/c.jpg")
        );

        complaintVoteRepository.saveAndFlush(new ComplaintVote(complaint, voter));
        ComplaintVote duplicateVote = new ComplaintVote(complaint, voter);

        assertThatThrownBy(() -> complaintVoteRepository.saveAndFlush(duplicateVote))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldSaveComplaintHistoryInChronologicalOrderAndAllowNullActor() {
        Department dept = createDepartment("HistDept");
        User reporter = createUser("histrep", Role.STUDENT, null);
        Category category = categoryRepository.saveAndFlush(
                new Category("HistCat-" + uniqueSuffix(), "Category", dept)
        );
        Complaint complaint = complaintRepository.saveAndFlush(
                new Complaint("Wi-Fi down", "No Wi-Fi in library", "Library", reporter, category, dept, "uploads/w.jpg")
        );

        ComplaintHistory first = new ComplaintHistory(
                complaint,
                reporter,
                ComplaintAction.REPORTED,
                null,
                ComplaintStatus.REPORTED,
                "Complaint reported by student."
        );
        first.setCreatedAt(Instant.parse("2026-12-25T08:00:00Z"));

        ComplaintHistory second = new ComplaintHistory(
                complaint,
                null,
                ComplaintAction.ESCALATED,
                ComplaintStatus.ASSIGNED,
                ComplaintStatus.ASSIGNED,
                "Complaint escalated after 48 hours."
        );
        second.setCreatedAt(Instant.parse("2026-12-27T08:00:00Z"));

        complaintHistoryRepository.saveAndFlush(second);
        complaintHistoryRepository.saveAndFlush(first);
        entityManager.clear();

        List<ComplaintHistory> history = complaintHistoryRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(complaint.getId());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getAction()).isEqualTo(ComplaintAction.REPORTED);
        assertThat(history.get(0).getActor()).isNotNull();
        assertThat(history.get(1).getAction()).isEqualTo(ComplaintAction.ESCALATED);
        assertThat(history.get(1).getActor()).isNull();
    }

    @Test
    void shouldAllowRunningSeedSqlTwiceWithoutDuplicates() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/seed.sql");
        String seedSql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        jdbcTemplate.execute(seedSql);
        jdbcTemplate.execute(seedSql);

        Integer deptCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM departments WHERE name IN "
                        + "('Electrical', 'Maintenance', 'IT Support', 'Water and Plumbing', 'Housekeeping')",
                Integer.class
        );
        Integer catCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM categories WHERE name IN ("
                        + "'Power Failure', 'Light or Fan Issue', "
                        + "'Broken Furniture', 'Building Damage', "
                        + "'Wi-Fi Issue', 'Computer or Network Issue', "
                        + "'Water Leakage', 'Water Supply Issue', "
                        + "'Unclean Area', 'Waste Management')",
                Integer.class
        );

        assertThat(deptCount).isEqualTo(5);
        assertThat(catCount).isEqualTo(10);
    }
}
