package com.infraresolve.escalation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.dto.UpdateExpectedResolutionRequest;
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
import com.infraresolve.scheduler.ComplaintEscalationScheduler;
import com.infraresolve.service.ComplaintEscalationProcessor;
import com.infraresolve.service.ComplaintEscalationService;
import com.infraresolve.service.ComplaintVoteService;
import com.infraresolve.service.DepartmentComplaintService;
import jakarta.persistence.EntityManager;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintEscalationIntegrationTest {

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void registerUploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload.dir", () -> tempUploadDir.toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private ComplaintEscalationService escalationService;

    @Autowired
    private ComplaintEscalationProcessor escalationProcessor;

    @Autowired
    private DepartmentComplaintService departmentComplaintService;

    @Autowired
    private ComplaintVoteService complaintVoteService;

    @Autowired
    private ComplaintRepository complaintRepository;

    @MockitoSpyBean
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private ComplaintVoteRepository complaintVoteRepository;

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

    @Autowired
    private EntityManager entityManager;

    @AfterEach
    void cleanup() {
        reset(complaintHistoryRepository);
        complaintHistoryRepository.deleteAll();
        complaintVoteRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldEnforceEligibilityRulesPreserveLifecycleAndPreventDuplicates() throws Exception {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCategory = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("Reporter One", "esc-student@example.com", Role.STUDENT, null, true);
        User voter = createUser("Voter One", "esc-voter@example.com", Role.STUDENT, null, true);
        User official = createUser("Electrical Official", "esc-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);
        User admin = createUser("Admin User", "esc-admin@example.com", Role.ADMIN, null, true);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        Complaint tooRecent = saveComplaintWithTimestamps(
                "47h59m complaint", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(47)).minus(Duration.ofMinutes(59)), null, null);
        Complaint exactBoundary = saveComplaintWithTimestamps(
                "Exact 48h complaint", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(48)), null, null);
        Complaint overdueReported = saveComplaintWithTimestamps(
                "Overdue reported", student, powerCategory, null, ComplaintStatus.REPORTED,
                now.minus(Duration.ofHours(50)), null, null);
        Complaint overdueWithVoteAndExpectedDate = saveComplaintWithTimestamps(
                "Overdue with vote and expected date", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(49)), null, null);
        overdueWithVoteAndExpectedDate.setExpectedResolutionAt(now.plus(Duration.ofDays(3)));
        complaintRepository.saveAndFlush(overdueWithVoteAndExpectedDate);
        complaintVoteRepository.saveAndFlush(new ComplaintVote(overdueWithVoteAndExpectedDate, voter));

        Complaint alreadyAcknowledged = saveComplaintWithTimestamps(
                "Acknowledged", student, powerCategory, electrical, ComplaintStatus.IN_PROGRESS,
                now.minus(Duration.ofHours(60)), now.minus(Duration.ofHours(55)), null);
        Complaint resolved = saveComplaintWithTimestamps(
                "Resolved", student, powerCategory, electrical, ComplaintStatus.RESOLVED,
                now.minus(Duration.ofHours(60)), now.minus(Duration.ofHours(55)), null);
        Complaint closed = saveComplaintWithTimestamps(
                "Closed", student, powerCategory, electrical, ComplaintStatus.CLOSED,
                now.minus(Duration.ofHours(60)), now.minus(Duration.ofHours(55)), null);
        Complaint reopened = saveComplaintWithTimestamps(
                "Reopened", student, powerCategory, electrical, ComplaintStatus.REOPENED,
                now.minus(Duration.ofHours(60)), now.minus(Duration.ofHours(55)), null);

        // Touch updatedAt on tooRecent to verify updatedAt does not affect escalation, and on overdueReported to verify recent updates don't reset the 48h clock
        jdbcTemplate.update("UPDATE complaints SET updated_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now.minus(Duration.ofMinutes(1))), overdueReported.getId());

        int escalatedCount = escalationService.escalateOverdueComplaints(now);
        assertThat(escalatedCount).isEqualTo(3);

        // Second run must be a no-op (duplicate prevention); +1s keeps tooRecent under 48h
        int secondRunCount = escalationService.escalateOverdueComplaints(now.plusSeconds(1));
        assertThat(secondRunCount).isEqualTo(0);

        Complaint reloadedTooRecent = complaintRepository.findById(tooRecent.getId()).orElseThrow();
        assertThat(reloadedTooRecent.getEscalatedAt()).isNull();

        Complaint reloadedBoundary = complaintRepository.findById(exactBoundary.getId()).orElseThrow();
        assertThat(reloadedBoundary.getEscalatedAt()).isEqualTo(now);
        assertThat(reloadedBoundary.getStatus()).isEqualTo(ComplaintStatus.ASSIGNED);
        assertThat(reloadedBoundary.getPriority()).isEqualTo(ComplaintPriority.MEDIUM);
        assertThat(reloadedBoundary.getDepartment().getId()).isEqualTo(electrical.getId());
        assertThat(reloadedBoundary.getFirstResponseAt()).isNull();

        Complaint reloadedReported = complaintRepository.findById(overdueReported.getId()).orElseThrow();
        assertThat(reloadedReported.getEscalatedAt()).isEqualTo(now);
        assertThat(reloadedReported.getStatus()).isEqualTo(ComplaintStatus.REPORTED);

        Complaint reloadedVoted = complaintRepository.findById(overdueWithVoteAndExpectedDate.getId()).orElseThrow();
        assertThat(reloadedVoted.getEscalatedAt()).isEqualTo(now);
        assertThat(complaintVoteRepository.countByComplaintId(reloadedVoted.getId())).isEqualTo(1L);

        List<ComplaintHistory> boundaryHistory = complaintHistoryRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(exactBoundary.getId());
        assertThat(boundaryHistory).hasSize(1);
        ComplaintHistory escEntry = boundaryHistory.get(0);
        assertThat(escEntry.getAction()).isEqualTo(ComplaintAction.ESCALATED);
        assertThat(escEntry.getActor()).isNull();
        assertThat(escEntry.getOldStatus()).isEqualTo(ComplaintStatus.ASSIGNED);
        assertThat(escEntry.getNewStatus()).isEqualTo(ComplaintStatus.ASSIGNED);
        assertThat(escEntry.getNote()).isEqualTo(ComplaintEscalationProcessor.ESCALATION_NOTE);

        assertThat(complaintRepository.findById(alreadyAcknowledged.getId()).orElseThrow().getEscalatedAt()).isNull();
        assertThat(complaintRepository.findById(resolved.getId()).orElseThrow().getEscalatedAt()).isNull();
        assertThat(complaintRepository.findById(closed.getId()).orElseThrow().getEscalatedAt()).isNull();
        assertThat(complaintRepository.findById(reopened.getId()).orElseThrow().getEscalatedAt()).isNull();

        // Escalated ASSIGNED complaint remains votable, acknowledgeable, updatable, and resolvable, preserving escalatedAt
        complaintVoteService.castVote(exactBoundary.getId(), voter.getEmail());
        assertThat(complaintVoteRepository.countByComplaintId(exactBoundary.getId())).isEqualTo(1L);

        departmentComplaintService.acknowledgeComplaint(exactBoundary.getId(), official.getEmail());
        Complaint afterAck = complaintRepository.findById(exactBoundary.getId()).orElseThrow();
        assertThat(afterAck.getStatus()).isEqualTo(ComplaintStatus.IN_PROGRESS);
        assertThat(afterAck.getFirstResponseAt()).isNotNull();
        assertThat(afterAck.getEscalatedAt()).isEqualTo(now);

        UpdateExpectedResolutionRequest expectedReq = new UpdateExpectedResolutionRequest();
        expectedReq.setExpectedResolutionAt(Instant.now().plus(Duration.ofDays(2)));
        departmentComplaintService.updateExpectedResolution(exactBoundary.getId(), expectedReq, official.getEmail());

        MockHttpSession officialSession = login(official.getEmail(), "Password123!");
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf").session(officialSession))
                .andExpect(status().isOk())
                .andReturn();
        String resolveCsrf = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("token").asText();

        BufferedImage img = new BufferedImage(80, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 80, 60);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", baos);
        MockMultipartFile afterPhoto = new MockMultipartFile("photo", "fixed.jpg", "image/jpeg", baos.toByteArray());

        mockMvc.perform(multipart("/api/department/complaints/" + exactBoundary.getId() + "/resolve")
                        .file(afterPhoto)
                        .param("resolutionNote", "Replaced damaged wiring and tested power.")
                        .with(req -> {
                            req.setMethod("PUT");
                            return req;
                        })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", resolveCsrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty());

        Complaint afterResolve = complaintRepository.findById(exactBoundary.getId()).orElseThrow();
        assertThat(afterResolve.getEscalatedAt()).isEqualTo(now);
        assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(exactBoundary.getId()))
                .extracting(ComplaintHistory::getAction)
                .containsExactly(
                        ComplaintAction.ESCALATED,
                        ComplaintAction.ACKNOWLEDGED,
                        ComplaintAction.EXPECTED_DATE_UPDATED,
                        ComplaintAction.RESOLVED);

        // Admin detail endpoint returns escalatedAt accurately
        MockHttpSession adminSession = login(admin.getEmail(), "Password123!");
        mockMvc.perform(get("/api/complaints/" + exactBoundary.getId()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void shouldOrderCandidatesRespectBatchSizeAndSkipStaleOrMissingCandidates() {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCategory = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("Batch Reporter", "batch-student@example.com", Role.STUDENT, null, true);
        User official = createUser("Batch Official", "batch-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant oldestTs = now.minus(Duration.ofHours(72));

        // Create 105 overdue complaints; first two share the exact same oldest timestamp to verify ID tie-breaking
        Complaint oldestA = saveComplaintWithTimestamps(
                "Oldest A", student, powerCategory, electrical, ComplaintStatus.ASSIGNED, oldestTs, null, null);
        Complaint oldestB = saveComplaintWithTimestamps(
                "Oldest B", student, powerCategory, electrical, ComplaintStatus.ASSIGNED, oldestTs, null, null);

        for (int i = 0; i < 103; i++) {
            saveComplaintWithTimestamps(
                    "Batch " + i,
                    student,
                    powerCategory,
                    electrical,
                    ComplaintStatus.ASSIGNED,
                    oldestTs.plus(Duration.ofMinutes(i + 1)),
                    null,
                    null);
        }

        List<Long> firstBatch = complaintRepository.findEscalationCandidateIds(
                ComplaintEscalationService.ELIGIBLE_STATUSES,
                now.minus(Duration.ofHours(48)),
                PageRequest.of(0, ComplaintEscalationService.BATCH_SIZE));
        assertThat(firstBatch).hasSize(100);
        assertThat(firstBatch.get(0)).isEqualTo(oldestA.getId());
        assertThat(firstBatch.get(1)).isEqualTo(oldestB.getId());

        // Stale candidate: acknowledge oldestA before processor runs on it
        departmentComplaintService.acknowledgeComplaint(oldestA.getId(), official.getEmail());
        assertThat(escalationProcessor.escalateComplaint(oldestA.getId(), now)).isFalse();
        assertThat(complaintRepository.findById(oldestA.getId()).orElseThrow().getEscalatedAt()).isNull();

        // Missing candidate is skipped safely
        assertThat(escalationProcessor.escalateComplaint(99999999L, now)).isFalse();

        // Batch 1 escalates 100 remaining eligible complaints; Batch 2 escalates the remaining 4
        int batch1Escalated = escalationService.escalateOverdueComplaints(now);
        int batch2Escalated = escalationService.escalateOverdueComplaints(now);
        assertThat(batch1Escalated).isEqualTo(100);
        assertThat(batch2Escalated).isEqualTo(4);
    }

    @Test
    void shouldHandleConcurrentEscalationsAndConcurrentAcknowledgmentSafely() throws Exception {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCategory = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("Conc Reporter", "conc-esc-student@example.com", Role.STUDENT, null, true);
        User official = createUser("Conc Official", "conc-esc-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Complaint c1 = saveComplaintWithTimestamps(
                "Concurrent Escalation Target", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(50)), null, null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            Future<Boolean> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return escalationProcessor.escalateComplaint(c1.getId(), now);
            });
            Future<Boolean> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return escalationProcessor.escalateComplaint(c1.getId(), now.plusSeconds(5));
            });

            ready.await();
            start.countDown();

            boolean r1 = f1.get();
            boolean r2 = f2.get();
            assertThat(r1 ^ r2).isTrue();

            List<ComplaintHistory> histories = complaintHistoryRepository
                    .findByComplaintIdOrderByCreatedAtAscIdAsc(c1.getId());
            assertThat(histories).hasSize(1);
            assertThat(histories.get(0).getAction()).isEqualTo(ComplaintAction.ESCALATED);

            // Concurrent acknowledgment vs escalation
            Complaint c2 = saveComplaintWithTimestamps(
                    "Concurrent Ack vs Escalation", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                    now.minus(Duration.ofHours(50)), null, null);

            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch start2 = new CountDownLatch(1);

            Future<Boolean> escFuture = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                return escalationProcessor.escalateComplaint(c2.getId(), now);
            });
            Future<Boolean> ackFuture = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                departmentComplaintService.acknowledgeComplaint(c2.getId(), official.getEmail());
                return true;
            });

            ready2.await();
            start2.countDown();

            boolean escalated = escFuture.get();
            boolean acknowledged = ackFuture.get();
            assertThat(acknowledged).isTrue();

            Complaint finalC2 = complaintRepository.findById(c2.getId()).orElseThrow();
            assertThat(finalC2.getStatus()).isEqualTo(ComplaintStatus.IN_PROGRESS);
            assertThat(finalC2.getFirstResponseAt()).isNotNull();

            List<ComplaintHistory> c2History = complaintHistoryRepository
                    .findByComplaintIdOrderByCreatedAtAscIdAsc(c2.getId());
            if (escalated) {
                assertThat(finalC2.getEscalatedAt()).isEqualTo(now);
                assertThat(c2History).extracting(ComplaintHistory::getAction)
                        .containsExactlyInAnyOrder(ComplaintAction.ESCALATED, ComplaintAction.ACKNOWLEDGED);
            } else {
                assertThat(finalC2.getEscalatedAt()).isNull();
                assertThat(c2History).extracting(ComplaintHistory::getAction)
                        .containsExactly(ComplaintAction.ACKNOWLEDGED);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void shouldRollBackEscalationOnHistoryFailureWithoutBlockingOtherCandidates() {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCategory = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("Rollback Reporter", "rb-esc-student@example.com", Role.STUDENT, null, true);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Complaint failFirst = saveComplaintWithTimestamps(
                "Fail First", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(55)), null, null);
        Complaint succeedSecond = saveComplaintWithTimestamps(
                "Succeed Second", student, powerCategory, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(50)), null, null);

        AtomicBoolean simulateFailure = new AtomicBoolean(true);
        doThrow(new RuntimeException("Simulated history persistence failure"))
                .when(complaintHistoryRepository)
                .saveAndFlush(argThat(h -> simulateFailure.get()
                        && h != null
                        && h.getAction() == ComplaintAction.ESCALATED
                        && h.getComplaint().getId().equals(failFirst.getId())));

        int escalatedCount = escalationService.escalateOverdueComplaints(now);
        assertThat(escalatedCount).isEqualTo(1);

        Complaint reloadedFail = complaintRepository.findById(failFirst.getId()).orElseThrow();
        assertThat(reloadedFail.getEscalatedAt()).isNull();
        assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(failFirst.getId())).isEmpty();

        Complaint reloadedSuccess = complaintRepository.findById(succeedSecond.getId()).orElseThrow();
        assertThat(reloadedSuccess.getEscalatedAt()).isEqualTo(now);

        // Retry after clearing simulated failure
        simulateFailure.set(false);
        int retryCount = escalationService.escalateOverdueComplaints(now.plusSeconds(30));
        assertThat(retryCount).isEqualTo(1);
        assertThat(complaintRepository.findById(failFirst.getId()).orElseThrow().getEscalatedAt())
                .isEqualTo(now.plusSeconds(30));
    }

    @Test
    void shouldProtectAndFilterAdminEscalatedComplaintsApiAndVerifySchedulerConfig() throws Exception {
        // Verify scheduler is disabled in test profile while service remains available
        assertThat(applicationContext.getBeansOfType(ComplaintEscalationScheduler.class)).isEmpty();
        assertThat(escalationService).isNotNull();

        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department itSupport = departmentRepository.findByName("IT Support").orElseThrow();
        Category elecCat = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();
        Category itCat = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(itSupport.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("API Student", "api-esc-student@example.com", Role.STUDENT, null, true);
        User staff = createUser("API Staff", "api-esc-staff@example.com", Role.STAFF, null, true);
        User voter = createUser("API Voter", "api-esc-voter@example.com", Role.STUDENT, null, true);
        User official = createUser("API Official", "api-esc-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);
        User admin = createUser("API Admin", "api-esc-admin@example.com", Role.ADMIN, null, true);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        saveComplaintWithTimestamps(
                "Non-escalated", student, elecCat, electrical, ComplaintStatus.ASSIGNED,
                now.minus(Duration.ofHours(10)), null, null);
        Complaint escInProgress = saveComplaintWithTimestamps(
                "Escalated In Progress", student, elecCat, electrical, ComplaintStatus.IN_PROGRESS,
                now.minus(Duration.ofHours(60)), now.minus(Duration.ofHours(5)), now.minus(Duration.ofHours(10)));
        Complaint escResolved = saveComplaintWithTimestamps(
                "Escalated Resolved", student, itCat, itSupport, ComplaintStatus.RESOLVED,
                now.minus(Duration.ofHours(70)), now.minus(Duration.ofHours(6)), now.minus(Duration.ofHours(4)));
        Complaint escClosed = saveComplaintWithTimestamps(
                "Escalated Closed", student, elecCat, electrical, ComplaintStatus.CLOSED,
                now.minus(Duration.ofHours(80)), now.minus(Duration.ofHours(7)), now.minus(Duration.ofHours(2)));

        complaintVoteRepository.saveAndFlush(new ComplaintVote(escClosed, voter));

        MockHttpSession adminSession = login(admin.getEmail(), "Password123!");
        MockHttpSession studentSession = login(student.getEmail(), "Password123!");
        MockHttpSession staffSession = login(staff.getEmail(), "Password123!");
        MockHttpSession officialSession = login(official.getEmail(), "Password123!");

        // Unauthenticated and non-admin access denied
        mockMvc.perform(get("/api/admin/complaints/escalated")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/complaints/escalated").session(studentSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/complaints/escalated").session(staffSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/complaints/escalated").session(officialSession)).andExpect(status().isForbidden());

        // Admin default listing: escalatedAt DESC (escClosed, escResolved, escInProgress)
        mockMvc.perform(get("/api/admin/complaints/escalated").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(escClosed.getId()))
                .andExpect(jsonPath("$[0].voteCount").value(1))
                .andExpect(jsonPath("$[0].affectedUserCount").value(2))
                .andExpect(jsonPath("$[0].beforePhotoPath").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(escResolved.getId()))
                .andExpect(jsonPath("$[2].id").value(escInProgress.getId()));

        // Filters: status, categoryId, combined, empty, invalid
        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("status", "RESOLVED")
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(escResolved.getId()));

        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("categoryId", elecCat.getId().toString())
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("status", "CLOSED")
                        .param("categoryId", elecCat.getId().toString())
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(escClosed.getId()));

        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("status", "REPORTED")
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("status", "INVALID_STATUS")
                        .session(adminSession))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/admin/complaints/escalated")
                        .param("categoryId", "0")
                        .session(adminSession))
                .andExpect(status().isBadRequest());

        // Deactivated admin is denied
        admin.setActive(false);
        userRepository.saveAndFlush(admin);
        mockMvc.perform(get("/api/admin/complaints/escalated").session(adminSession))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(String name, String email, Role role, Department department, boolean active) {
        User user = new User(name, email, passwordEncoder.encode("Password123!"), role, department);
        user.setActive(active);
        return userRepository.saveAndFlush(user);
    }

    private Complaint saveComplaintWithTimestamps(
            String title,
            User reporter,
            Category category,
            Department department,
            ComplaintStatus status,
            Instant createdAt,
            Instant firstResponseAt,
            Instant escalatedAt) {
        Complaint complaint = new Complaint(
                title,
                "Detailed description for " + title,
                "Block A",
                reporter,
                category,
                department,
                "complaints/before/" + UUID.randomUUID() + ".jpg");
        complaint.setStatus(status);
        complaint.setPriority(ComplaintPriority.MEDIUM);
        complaint.setFirstResponseAt(firstResponseAt);
        complaint.setEscalatedAt(escalatedAt);
        Complaint saved = complaintRepository.saveAndFlush(complaint);
        jdbcTemplate.update(
                "UPDATE complaints SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(createdAt),
                saved.getId());
        entityManager.clear();
        return complaintRepository.findById(saved.getId()).orElseThrow();
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        JsonNode csrfJson = objectMapper.readTree(csrfResult.getResponse().getContentAsString());
        String csrfToken = csrfJson.get("token").asText();

        mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password))))
                .andExpect(status().isOk());
        return session;
    }
}
