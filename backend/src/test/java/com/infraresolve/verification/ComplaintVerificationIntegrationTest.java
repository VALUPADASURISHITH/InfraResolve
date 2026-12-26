package com.infraresolve.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.dto.ConfirmComplaintRequest;
import com.infraresolve.dto.ReopenComplaintRequest;
import com.infraresolve.dto.UpdateExpectedResolutionRequest;
import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.ConflictException;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.ComplaintVoteRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.service.ComplaintEscalationService;
import com.infraresolve.service.ComplaintService;
import com.infraresolve.service.DepartmentComplaintService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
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
class ComplaintVerificationIntegrationTest {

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
    private ComplaintService complaintService;

    @Autowired
    private DepartmentComplaintService departmentComplaintService;

    @Autowired
    private ComplaintEscalationService escalationService;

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

    @AfterEach
    void cleanup() {
        complaintHistoryRepository.deleteAll();
        complaintVoteRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldSupportMultipleRepairAttemptsHistoricalPhotosVotingEscalationAndClosure() throws Exception {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department itSupport = departmentRepository.findByName("IT Support").orElseThrow();
        Category powerCat = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User student = createUser("Student Reporter", "ver-student@example.com", Role.STUDENT, null, true);
        User otherStudent = createUser("Other Student", "ver-other@example.com", Role.STUDENT, null, true);
        User voter = createUser("Voter User", "ver-voter@example.com", Role.STUDENT, null, true);
        User official = createUser("Elec Official", "ver-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);
        User otherOfficial = createUser("IT Official", "ver-it-official@example.com", Role.DEPARTMENT_OFFICIAL, itSupport, true);
        User admin = createUser("Admin User", "ver-admin@example.com", Role.ADMIN, null, true);

        MockHttpSession studentSession = login(student.getEmail(), "Password123!");
        MockHttpSession otherSession = login(otherStudent.getEmail(), "Password123!");
        MockHttpSession voterSession = login(voter.getEmail(), "Password123!");
        MockHttpSession officialSession = login(official.getEmail(), "Password123!");
        MockHttpSession otherOfficialSession = login(otherOfficial.getEmail(), "Password123!");
        MockHttpSession adminSession = login(admin.getEmail(), "Password123!");

        // 1. Create complaint (auto-assigned to Electrical)
        MockMultipartFile beforeFile = createColoredImage("before.jpg", "jpg", Color.BLACK);
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints")
                        .file(beforeFile)
                        .param("title", "Classroom fan broken")
                        .param("description", "Ceiling fan makes noise and stops")
                        .param("location", "Room 301")
                        .param("categoryId", powerCat.getId().toString())
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession)))
                .andExpect(status().isCreated())
                .andReturn();
        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Simulate 49-hour age and trigger Phase 8 escalation before first acknowledgment
        Instant createdPast = Instant.now().truncatedTo(ChronoUnit.MICROS).minus(Duration.ofHours(49));
        jdbcTemplate.update(
                "UPDATE complaints SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(createdPast),
                complaintId);
        assertThat(escalationService.escalateOverdueComplaints(Instant.now().truncatedTo(ChronoUnit.MICROS))).isEqualTo(1);
        Instant originalEscalatedAt = complaintRepository.findById(complaintId).orElseThrow().getEscalatedAt();
        assertThat(originalEscalatedAt).isNotNull();

        // Voter votes on ASSIGNED complaint
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(voterSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(voterSession)))
                .andExpect(status().isCreated());

        // 2. Official acknowledges ASSIGNED complaint
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        Instant originalFirstResponseAt = complaintRepository.findById(complaintId).orElseThrow().getFirstResponseAt();
        assertThat(originalFirstResponseAt).isNotNull();

        // 3. First resolution attempt (RED image)
        mockMvc.perform(multipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(createColoredImage("fix1.jpg", "jpg", Color.RED))
                        .param("resolutionNote", "Attempt 1: replaced capacitor.")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        String resolvedAt1 = fetchResolvedAt(complaintId, studentSession);

        // 4. Reporter reopens (attempt 1 -> REOPENED)
        mockMvc.perform(put("/api/complaints/" + complaintId + "/reopen")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("  Fan still stops after 2 minutes.  ", resolvedAt1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REOPENED"))
                .andExpect(jsonPath("$.closedAt").isEmpty())
                .andExpect(jsonPath("$.resolvedAt").isEmpty())
                .andExpect(jsonPath("$.resolutionNote").isEmpty())
                .andExpect(jsonPath("$.afterPhotoUrl").isEmpty())
                .andExpect(jsonPath("$.expectedResolutionAt").isEmpty())
                .andExpect(jsonPath("$.firstResponseAt").isNotEmpty())
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty());

        // Current after-photo returns 404 while REOPENED, before-photo remains 200
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(studentSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(studentSession))
                .andExpect(status().isOk());

        // Escalation does NOT re-escalate REOPENED complaints
        assertThat(escalationService.escalateOverdueComplaints(Instant.now().truncatedTo(ChronoUnit.MICROS))).isEqualTo(0);

        // Voting regression: REOPENED appears in discovery, allows new vote & withdrawal without resetting existing votes
        mockMvc.perform(get("/api/complaints/discover").session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(complaintId))
                .andExpect(jsonPath("$[0].voteCount").value(1));
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(otherSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(otherSession)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.voteCount").value(2));
        mockMvc.perform(delete("/api/complaints/" + complaintId + "/votes")
                        .session(otherSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(otherSession)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voteCount").value(1));

        // Direct REOPENED -> RESOLVED is rejected (409)
        mockMvc.perform(multipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(createColoredImage("skip.jpg", "jpg", Color.YELLOW))
                        .param("resolutionNote", "Skipping acknowledge")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isConflict());

        // Wrong department cannot acknowledge REOPENED complaint (404)
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(otherOfficialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(otherOfficialSession)))
                .andExpect(status().isNotFound());

        // 5. Official acknowledges REOPENED complaint -> IN_PROGRESS, preserves firstResponseAt & escalatedAt
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        // Repeated acknowledgment returns 409
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isConflict());

        // Expected resolution date can be updated on re-acknowledged complaint
        UpdateExpectedResolutionRequest expReq = new UpdateExpectedResolutionRequest();
        expReq.setExpectedResolutionAt(Instant.now().plus(Duration.ofDays(2)));
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expReq)))
                .andExpect(status().isOk());

        // 6. Second resolution attempt (GREEN PNG)
        mockMvc.perform(multipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(createColoredImage("fix2.png", "png", Color.GREEN))
                        .param("resolutionNote", "Attempt 2: replaced motor bearing.")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        String resolvedAt2 = fetchResolvedAt(complaintId, studentSession);

        // Stale reopen using attempt 1's resolvedAt must be rejected (409)
        mockMvc.perform(put("/api/complaints/" + complaintId + "/reopen")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("Stale reopen from attempt 1", resolvedAt1)))
                .andExpect(status().isConflict());

        // 7. Third cycle: reopen with resolvedAt2 -> acknowledge -> third resolution (BLUE JPG) -> confirm CLOSED
        mockMvc.perform(put("/api/complaints/" + complaintId + "/reopen")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("Still vibrating at high speed.", resolvedAt2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REOPENED"));
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(createColoredImage("fix3.jpg", "jpg", Color.BLUE))
                        .param("resolutionNote", "Attempt 3: balanced blades and tested.")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isOk());

        String resolvedAt3 = fetchResolvedAt(complaintId, studentSession);

        // Stale confirm using attempt 1's resolvedAt must be rejected (409)
        mockMvc.perform(put("/api/complaints/" + complaintId + "/confirm")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedAt1)))
                .andExpect(status().isConflict());

        // Confirm resolution with current resolvedAt3 -> CLOSED
        mockMvc.perform(put("/api/complaints/" + complaintId + "/confirm")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedAt3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty())
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty())
                .andExpect(jsonPath("$.voteCount").value(1))
                .andExpect(jsonPath("$.escalatedAt").isNotEmpty());

        // CLOSED is terminal: repeated confirm or reopen returns 409; voting rejected; excluded from discovery
        mockMvc.perform(put("/api/complaints/" + complaintId + "/confirm")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedAt3)))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/complaints/" + complaintId + "/reopen")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("Cannot reopen closed complaint", resolvedAt3)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(otherSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(otherSession)))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/complaints/discover").session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/complaints/voted").session(voterSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("CLOSED"))
                .andExpect(jsonPath("$[0].resolutionNote").doesNotExist());

        // Escalation remains visible in Admin escalated API after closure
        mockMvc.perform(get("/api/admin/complaints/escalated").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(complaintId))
                .andExpect(jsonPath("$[0].status").value("CLOSED"));

        Complaint finalComplaint = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(finalComplaint.getFirstResponseAt()).isEqualTo(originalFirstResponseAt);
        assertThat(finalComplaint.getEscalatedAt()).isEqualTo(originalEscalatedAt);

        // History response & historical photo integrity
        MvcResult histRes = mockMvc.perform(get("/api/complaints/" + complaintId + "/history").session(studentSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode histArr = objectMapper.readTree(histRes.getResponse().getContentAsString());
        List<JsonNode> resolvedNodes = new java.util.ArrayList<>();
        Long nonEvidenceHistoryId = null;
        for (JsonNode node : histArr) {
            assertThat(node.has("evidencePhotoPath")).isFalse();
            if ("RESOLVED".equals(node.get("action").asText())) {
                assertThat(node.get("evidencePhotoUrl").asText()).contains("/history/");
                resolvedNodes.add(node);
            } else {
                assertThat(node.get("evidencePhotoUrl").isNull()).isTrue();
                nonEvidenceHistoryId = node.get("id").asLong();
            }
        }
        assertThat(resolvedNodes).hasSize(3);

        // Verify each historical URL returns its exact distinct image (RED, GREEN, BLUE) & security headers
        assertImageDominantColor(resolvedNodes.get(0).get("evidencePhotoUrl").asText(), studentSession, Color.RED);
        assertImageDominantColor(resolvedNodes.get(1).get("evidencePhotoUrl").asText(), officialSession, Color.GREEN);
        assertImageDominantColor(resolvedNodes.get(2).get("evidencePhotoUrl").asText(), adminSession, Color.BLUE);
        assertImageDominantColor("/api/complaints/" + complaintId + "/after-photo", studentSession, Color.BLUE);

        // Historical photo authorization & edge cases
        String firstHistUrl = resolvedNodes.get(0).get("evidencePhotoUrl").asText();
        mockMvc.perform(get(firstHistUrl)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(firstHistUrl).session(otherSession)).andExpect(status().isNotFound());
        mockMvc.perform(get(firstHistUrl).session(voterSession)).andExpect(status().isNotFound());
        mockMvc.perform(get(firstHistUrl).session(otherOfficialSession)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/history/" + nonEvidenceHistoryId + "/photo")
                        .session(studentSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/history/999999/photo")
                        .session(studentSession))
                .andExpect(status().isNotFound());

        // Cross-complaint history ID rejection -> 404
        Complaint secondComplaint = saveComplaint("Second", student, powerCat, electrical, ComplaintStatus.RESOLVED);
        mockMvc.perform(get("/api/complaints/" + secondComplaint.getId()
                        + "/history/" + resolvedNodes.get(0).get("id").asText() + "/photo")
                        .session(studentSession))
                .andExpect(status().isNotFound());

        // Inactive department official is denied on historical photo & reopened acknowledgment
        electrical.setActive(false);
        departmentRepository.saveAndFlush(electrical);
        mockMvc.perform(get(firstHistUrl).session(officialSession)).andExpect(status().isConflict());
        Complaint reopenedForInactive = saveComplaint("Reopened Inactive", student, powerCat, electrical, ComplaintStatus.REOPENED);
        mockMvc.perform(put("/api/department/complaints/" + reopenedForInactive.getId() + "/acknowledge")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isConflict());
        electrical.setActive(true);
        departmentRepository.saveAndFlush(electrical);
    }

    @Test
    void shouldValidateReopeningReasonsAndEnforceAuthorizationAndCsrf() throws Exception {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCat = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();

        User staff = createUser("Staff Reporter", "auth-staff@example.com", Role.STAFF, null, true);
        User unrelated = createUser("Unrelated Staff", "auth-unrel@example.com", Role.STAFF, null, true);
        User voter = createUser("Auth Voter", "auth-voter@example.com", Role.STUDENT, null, true);
        User official = createUser("Auth Official", "auth-official@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);
        User admin = createUser("Auth Admin", "auth-admin@example.com", Role.ADMIN, null, true);

        Complaint resolved = saveComplaint("Broken light", staff, powerCat, electrical, ComplaintStatus.RESOLVED);
        complaintVoteRepository.saveAndFlush(new com.infraresolve.entity.ComplaintVote(resolved, voter));

        MockHttpSession staffSession = login(staff.getEmail(), "Password123!");
        MockHttpSession unrelatedSession = login(unrelated.getEmail(), "Password123!");
        MockHttpSession voterSession = login(voter.getEmail(), "Password123!");
        MockHttpSession officialSession = login(official.getEmail(), "Password123!");
        MockHttpSession adminSession = login(admin.getEmail(), "Password123!");

        String resolvedTs = fetchResolvedAt(resolved.getId(), staffSession);

        // Invalid reasons or missing/malformed expectedResolvedAt -> 400
        for (String body : List.of(
                "{}",
                reopenBody(null, resolvedTs),
                reopenBody("", resolvedTs),
                reopenBody("   ", resolvedTs),
                reopenBody("a".repeat(2001), resolvedTs),
                "{\"reason\":\"Valid reason\"}",
                "{\"reason\":\"Valid reason\",\"expectedResolvedAt\":\"not-a-timestamp\"}")) {
            mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/reopen")
                            .session(staffSession)
                            .header("X-CSRF-TOKEN", fetchCsrf(staffSession))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        for (String badConfirmBody : List.of("{}", "{\"expectedResolvedAt\":\"not-a-timestamp\"}")) {
            mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                            .session(staffSession)
                            .header("X-CSRF-TOKEN", fetchCsrf(staffSession))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badConfirmBody))
                    .andExpect(status().isBadRequest());
        }
        assertThat(complaintRepository.findById(resolved.getId()).orElseThrow().getStatus())
                .isEqualTo(ComplaintStatus.RESOLVED);

        // Unauthenticated & CSRF checks
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(staffSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(staffSession)
                        .header("X-CSRF-TOKEN", "invalid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isForbidden());

        // Role & ownership rejections
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(unrelatedSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(unrelatedSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(voterSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(voterSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(adminSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(adminSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isForbidden());

        // Staff reporter can reopen and confirm
        Complaint staffReopenable = saveComplaint("Staff Reopenable", staff, powerCat, electrical, ComplaintStatus.RESOLVED);
        String staffReopenTs = fetchResolvedAt(staffReopenable.getId(), staffSession);
        mockMvc.perform(put("/api/complaints/" + staffReopenable.getId() + "/reopen")
                        .session(staffSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(staffSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("  Staff verified issue persists.  ", staffReopenTs)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REOPENED"));

        // Legacy unlinked evidence protection: afterPhotoPath set but RESOLVED history has no matching evidencePhotoPath -> 409
        Complaint legacyUnlinked = new Complaint("Legacy Unlinked", "Desc", "Block B", staff, powerCat, electrical,
                "complaints/before/legacy-before.jpg");
        legacyUnlinked.setStatus(ComplaintStatus.RESOLVED);
        Instant legacyResolvedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        legacyUnlinked.setResolvedAt(legacyResolvedAt);
        legacyUnlinked.setResolutionNote("Legacy fix");
        legacyUnlinked.setAfterPhotoPath("complaints/after/legacy-unlinked.jpg");
        legacyUnlinked = complaintRepository.saveAndFlush(legacyUnlinked);
        complaintHistoryRepository.saveAndFlush(new ComplaintHistory(
                legacyUnlinked, official, ComplaintAction.RESOLVED,
                ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED, "Legacy fix"));

        mockMvc.perform(put("/api/complaints/" + legacyUnlinked.getId() + "/reopen")
                        .session(staffSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(staffSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reopenBody("Attempt reopen on unlinked legacy complaint", legacyResolvedAt.toString())))
                .andExpect(status().isConflict());
        assertThat(complaintRepository.findById(legacyUnlinked.getId()).orElseThrow().getAfterPhotoPath())
                .isEqualTo("complaints/after/legacy-unlinked.jpg");

        // Staff reporter can confirm
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(staffSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(staffSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // Deactivated reporter is denied
        String csrfBeforeDeactivate = fetchCsrf(staffSession);
        staff.setActive(false);
        userRepository.saveAndFlush(staff);
        mockMvc.perform(put("/api/complaints/" + resolved.getId() + "/confirm")
                        .session(staffSession)
                        .header("X-CSRF-TOKEN", csrfBeforeDeactivate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(resolvedTs)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldHandleConcurrentConfirmReopenAndRollbackTransactionsSafely() throws Exception {
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCat = categoryRepository.findAll().stream()
                .filter(c -> c.getDepartment().getId().equals(electrical.getId()))
                .findFirst()
                .orElseThrow();
        User student = createUser("Conc Student", "conc-ver@example.com", Role.STUDENT, null, true);
        User official = createUser("Conc Official", "conc-ver-off@example.com", Role.DEPARTMENT_OFFICIAL, electrical, true);

        // 1. Concurrent confirm vs reopen
        Complaint c1 = saveComplaintWithHistory("Conc 1", student, powerCat, electrical);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            Future<Boolean> confirmFut = pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    complaintService.confirmComplaint(c1.getId(), confirmReq(c1.getResolvedAt()), student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            Future<Boolean> reopenFut = pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    ReopenComplaintRequest req = new ReopenComplaintRequest();
                    req.setReason("Concurrent reopen reason");
                    req.setExpectedResolvedAt(c1.getResolvedAt());
                    complaintService.reopenComplaint(c1.getId(), req, student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            ready.await();
            start.countDown();
            assertThat(confirmFut.get() ^ reopenFut.get()).isTrue();

            // 2. Concurrent double confirm
            Complaint c2 = saveComplaintWithHistory("Conc 2", student, powerCat, electrical);
            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch start2 = new CountDownLatch(1);
            Future<Boolean> cf1 = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                try {
                    complaintService.confirmComplaint(c2.getId(), confirmReq(c2.getResolvedAt()), student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            Future<Boolean> cf2 = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                try {
                    complaintService.confirmComplaint(c2.getId(), confirmReq(c2.getResolvedAt()), student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            ready2.await();
            start2.countDown();
            assertThat(cf1.get() ^ cf2.get()).isTrue();
            assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(c2.getId()))
                    .filteredOn(h -> h.getAction() == ComplaintAction.CLOSED)
                    .hasSize(1);

            // 3. Concurrent double reopen with different reasons
            Complaint c3 = saveComplaintWithHistory("Conc 3", student, powerCat, electrical);
            String originalEvidence = c3.getAfterPhotoPath();
            CountDownLatch ready3 = new CountDownLatch(2);
            CountDownLatch start3 = new CountDownLatch(1);
            Future<Boolean> ro1 = pool.submit(() -> {
                ready3.countDown();
                start3.await();
                try {
                    ReopenComplaintRequest req = new ReopenComplaintRequest();
                    req.setReason("Reason Alpha");
                    req.setExpectedResolvedAt(c3.getResolvedAt());
                    complaintService.reopenComplaint(c3.getId(), req, student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            Future<Boolean> ro2 = pool.submit(() -> {
                ready3.countDown();
                start3.await();
                try {
                    ReopenComplaintRequest req = new ReopenComplaintRequest();
                    req.setReason("Reason Beta");
                    req.setExpectedResolvedAt(c3.getResolvedAt());
                    complaintService.reopenComplaint(c3.getId(), req, student.getEmail());
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            });
            ready3.await();
            start3.countDown();
            assertThat(ro1.get() ^ ro2.get()).isTrue();
            List<ComplaintHistory> c3Reopened = complaintHistoryRepository
                    .findByComplaintIdOrderByCreatedAtAscIdAsc(c3.getId())
                    .stream()
                    .filter(h -> h.getAction() == ComplaintAction.REOPENED)
                    .toList();
            assertThat(c3Reopened).hasSize(1);
            assertThat(c3Reopened.get(0).getNote()).isIn("Reason Alpha", "Reason Beta");
            assertThat(complaintHistoryRepository
                    .existsByComplaintIdAndActionAndEvidencePhotoPath(c3.getId(), ComplaintAction.RESOLVED, originalEvidence))
                    .isTrue();
        } finally {
            pool.shutdownNow();
        }

        // 3. Rollback during confirm, reopen, and 2nd resolution attempt (file cleanup)
        Complaint cRollback = saveComplaintWithHistory("Rollback Test", student, powerCat, electrical);
        AtomicBoolean failHistory = new AtomicBoolean(true);
        doThrow(new RuntimeException("Simulated history failure"))
                .when(complaintHistoryRepository)
                .saveAndFlush(argThat(h -> failHistory.get()
                        && h != null
                        && h.getComplaint().getId().equals(cRollback.getId())
                        && (h.getAction() == ComplaintAction.CLOSED
                                || h.getAction() == ComplaintAction.REOPENED
                                || h.getAction() == ComplaintAction.RESOLVED)));

        try {
            complaintService.confirmComplaint(cRollback.getId(), confirmReq(cRollback.getResolvedAt()), student.getEmail());
        } catch (RuntimeException ignored) {
        }
        assertThat(complaintRepository.findById(cRollback.getId()).orElseThrow().getStatus())
                .isEqualTo(ComplaintStatus.RESOLVED);
        assertThat(complaintRepository.findById(cRollback.getId()).orElseThrow().getClosedAt()).isNull();

        ReopenComplaintRequest reopenReq = new ReopenComplaintRequest();
        reopenReq.setReason("Rollback reopen reason");
        reopenReq.setExpectedResolvedAt(cRollback.getResolvedAt());
        try {
            complaintService.reopenComplaint(cRollback.getId(), reopenReq, student.getEmail());
        } catch (RuntimeException ignored) {
        }
        Complaint afterReopenRollback = complaintRepository.findById(cRollback.getId()).orElseThrow();
        assertThat(afterReopenRollback.getStatus()).isEqualTo(ComplaintStatus.RESOLVED);
        assertThat(afterReopenRollback.getAfterPhotoPath()).isNotNull();

        // Allow reopen & re-acknowledge, then simulate rollback on 2nd resolve -> only 2nd uploaded file is deleted
        failHistory.set(false);
        complaintService.reopenComplaint(cRollback.getId(), reopenReq, student.getEmail());
        departmentComplaintService.acknowledgeComplaint(cRollback.getId(), official.getEmail());

        long afterFilesBefore = countFiles(tempUploadDir.resolve("complaints").resolve("after"));
        failHistory.set(true);
        MockHttpSession officialSession = login(official.getEmail(), "Password123!");
        mockMvc.perform(multipart("/api/department/complaints/" + cRollback.getId() + "/resolve")
                        .file(createColoredImage("failed-fix2.jpg", "jpg", Color.ORANGE))
                        .param("resolutionNote", "Failed 2nd resolve")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(officialSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(officialSession)))
                .andExpect(status().isInternalServerError());
        failHistory.set(false);

        long afterFilesAfter = countFiles(tempUploadDir.resolve("complaints").resolve("after"));
        assertThat(afterFilesAfter).isEqualTo(afterFilesBefore);

        // Verify 1st historical repair photo remains accessible after 2nd resolution rollback
        ComplaintHistory firstResolved = complaintHistoryRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(cRollback.getId())
                .stream()
                .filter(h -> h.getAction() == ComplaintAction.RESOLVED)
                .findFirst()
                .orElseThrow();
        MockHttpSession studentSession = login(student.getEmail(), "Password123!");
        assertImageDominantColor(
                "/api/complaints/" + cRollback.getId() + "/history/" + firstResolved.getId() + "/photo",
                studentSession,
                Color.RED);
    }

    private long countFiles(Path dir) throws Exception {
        if (!Files.exists(dir)) {
            return 0;
        }
        try (var stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile).count();
        }
    }

    private void assertImageDominantColor(String url, MockHttpSession session, Color expected) throws Exception {
        MvcResult res = mockMvc.perform(get(url).session(session))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andReturn();
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()));
        assertThat(img).isNotNull();
        Color actual = new Color(img.getRGB(img.getWidth() / 2, img.getHeight() / 2));
        assertThat(Math.abs(actual.getRed() - expected.getRed())).isLessThan(30);
        assertThat(Math.abs(actual.getGreen() - expected.getGreen())).isLessThan(30);
        assertThat(Math.abs(actual.getBlue() - expected.getBlue())).isLessThan(30);
    }

    private MockMultipartFile createColoredImage(String filename, String format, Color color) throws Exception {
        BufferedImage img = new BufferedImage(80, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, 80, 60);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, format, baos);
        String mime = "png".equals(format) ? "image/png" : "image/jpeg";
        return new MockMultipartFile("photo", filename, mime, baos.toByteArray());
    }

    private User createUser(String name, String email, Role role, Department dept, boolean active) {
        User u = new User(name, email, passwordEncoder.encode("Password123!"), role, dept);
        u.setActive(active);
        return userRepository.saveAndFlush(u);
    }

    private Complaint saveComplaint(String title, User reporter, Category cat, Department dept, ComplaintStatus status) {
        Complaint c = new Complaint(title, "Desc " + title, "Block A", reporter, cat, dept,
                "complaints/before/dummy.jpg");
        c.setStatus(status);
        if (status == ComplaintStatus.RESOLVED) {
            c.setResolvedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
            c.setResolutionNote("Fixed");
            c.setAfterPhotoPath("complaints/after/dummy-after.jpg");
        }
        Complaint saved = complaintRepository.saveAndFlush(c);
        if (status == ComplaintStatus.RESOLVED) {
            ComplaintHistory h = new ComplaintHistory(saved, reporter, ComplaintAction.RESOLVED,
                    ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED, "Fixed");
            h.setEvidencePhotoPath("complaints/after/dummy-after.jpg");
            complaintHistoryRepository.saveAndFlush(h);
        }
        return saved;
    }

    private Complaint saveComplaintWithHistory(String title, User reporter, Category cat, Department dept)
            throws Exception {
        MockHttpSession session = login(reporter.getEmail(), "Password123!");
        MvcResult res = mockMvc.perform(multipart("/api/complaints")
                        .file(createColoredImage("b.jpg", "jpg", Color.BLACK))
                        .param("title", title)
                        .param("description", "Desc " + title)
                        .param("location", "Block A")
                        .param("categoryId", cat.getId().toString())
                        .session(session)
                        .header("X-CSRF-TOKEN", fetchCsrf(session)))
                .andExpect(status().isCreated())
                .andReturn();
        Long id = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        User official = userRepository.findByEmail("conc-ver-off@example.com").orElseThrow();
        departmentComplaintService.acknowledgeComplaint(id, official.getEmail());
        MockHttpSession offSession = login(official.getEmail(), "Password123!");
        mockMvc.perform(multipart("/api/department/complaints/" + id + "/resolve")
                        .file(createColoredImage("a.jpg", "jpg", Color.RED))
                        .param("resolutionNote", "Initial fix")
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .session(offSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(offSession)))
                .andExpect(status().isOk());
        return complaintRepository.findById(id).orElseThrow();
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String csrfToken = objectMapper.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();
        mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk());
        return session;
    }

    @Test
    void shouldReturnProperClientErrorsForUnsupportedMediaMethodsMissingPartsAndAccessDenied() throws Exception {
        User student = createUser("Err Student", "err-student@example.com", Role.STUDENT, null, true);
        MockHttpSession studentSession = login(student.getEmail(), "Password123!");

        // Unsupported Content-Type on multipart endpoint -> 415
        mockMvc.perform(post("/api/complaints")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));

        // Unsupported HTTP method -> 405 with Allow header
        mockMvc.perform(post("/api/complaints/1/confirm")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("PUT")))
                .andExpect(jsonPath("$.status").value(405));

        // Missing multipart photo part -> 400
        mockMvc.perform(multipart("/api/complaints")
                        .param("title", "No photo")
                        .param("description", "Missing photo part")
                        .param("location", "Block A")
                        .param("categoryId", "1")
                        .session(studentSession)
                        .header("X-CSRF-TOKEN", fetchCsrf(studentSession)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Service-level AccessDeniedException handled by GlobalExceptionHandler -> 403
        com.infraresolve.exception.GlobalExceptionHandler handler =
                new com.infraresolve.exception.GlobalExceptionHandler();
        var accessDeniedResp = handler.handleAccessDenied(
                new org.springframework.security.access.AccessDeniedException("Service denied"));
        assertThat(accessDeniedResp.getStatusCode().value()).isEqualTo(403);
        assertThat(accessDeniedResp.getBody().getMessage()).isEqualTo("Access denied");
    }

    private String fetchResolvedAt(Long complaintId, MockHttpSession session) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/complaints/" + complaintId).session(session))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("resolvedAt").asText();
    }

    private String confirmBody(String expectedResolvedAt) throws Exception {
        return objectMapper.writeValueAsString(Map.of("expectedResolvedAt", expectedResolvedAt));
    }

    private String reopenBody(String reason, String expectedResolvedAt) throws Exception {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("reason", reason);
        body.put("expectedResolvedAt", expectedResolvedAt);
        return objectMapper.writeValueAsString(body);
    }

    private ConfirmComplaintRequest confirmReq(Instant expectedResolvedAt) {
        ConfirmComplaintRequest req = new ConfirmComplaintRequest();
        req.setExpectedResolvedAt(expectedResolvedAt);
        return req;
    }

    private String fetchCsrf(MockHttpSession session) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();
    }
}
