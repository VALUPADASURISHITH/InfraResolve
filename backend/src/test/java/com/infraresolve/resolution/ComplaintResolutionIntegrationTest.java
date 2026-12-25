package com.infraresolve.resolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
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
import com.infraresolve.dto.ResolveComplaintRequest;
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
import com.infraresolve.repository.ComplaintVoteRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.service.ComplaintVoteService;
import com.infraresolve.service.DepartmentComplaintService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintResolutionIntegrationTest {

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
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private ComplaintVoteRepository complaintVoteRepository;

    @MockitoSpyBean
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private DepartmentComplaintService departmentComplaintService;

    @Autowired
    private ComplaintVoteService complaintVoteService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long tempDeptId;

    @AfterEach
    void cleanUp() throws Exception {
        reset(complaintHistoryRepository);
        complaintVoteRepository.deleteAll();
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
        if (tempDeptId != null) {
            departmentRepository.deleteById(tempDeptId);
            tempDeptId = null;
        }
        for (String sub : List.of("before", "after")) {
            Path dir = tempUploadDir.resolve("complaints").resolve(sub);
            if (Files.exists(dir)) {
                try (var stream = Files.list(dir)) {
                    for (Path p : stream.toList()) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        }
    }

    private record SessionCsrf(MockHttpSession session, String token, String headerName) {}

    private SessionCsrf loginUser(String email, String password) throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfRes.getResponse().getContentAsString());
        MockHttpSession session = (MockHttpSession) csrfRes.getRequest().getSession(false);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header(csrfJson.get("headerName").asText(), csrfJson.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        MvcResult nextCsrfRes = mockMvc.perform(get("/api/auth/csrf").session(authSession)).andReturn();
        JsonNode nextCsrf = objectMapper.readTree(nextCsrfRes.getResponse().getContentAsString());
        return new SessionCsrf(authSession, nextCsrf.get("token").asText(), nextCsrf.get("headerName").asText());
    }

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private byte[] createImageBytes(String format, Color color) throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(color);
            g.fillRect(0, 0, 16, 16);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, format, baos);
        return baos.toByteArray();
    }

    private MockMultipartHttpServletRequestBuilder putMultipart(String url) {
        MockMultipartHttpServletRequestBuilder builder = multipart(url);
        builder.with(request -> {
            request.setMethod("PUT");
            return request;
        });
        return builder;
    }

    @Test
    void shouldResolveInProgressComplaintVerifyHistoryAfterPhotoVotingAndAccessControl() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department maintenance = departmentRepository.findByName("Maintenance").orElseThrow();
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);

        String repEmail = uniqueEmail("res_rep");
        String otherStuEmail = uniqueEmail("res_ostu");
        String voterEmail = uniqueEmail("res_voter");
        String elecEmail = uniqueEmail("res_elec");
        String maintEmail = uniqueEmail("res_maint");
        String admEmail = uniqueEmail("res_adm");

        userRepository.saveAndFlush(new User("Reporter", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Other Stu", otherStuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Voter Stf", voterEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Elec Off", elecEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Maint Off", maintEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, maintenance));
        userRepository.saveAndFlush(new User("Admin", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        SessionCsrf repCtx = loginUser(repEmail, pass);
        SessionCsrf otherStuCtx = loginUser(otherStuEmail, pass);
        SessionCsrf voterCtx = loginUser(voterEmail, pass);
        SessionCsrf elecCtx = loginUser(elecEmail, pass);
        SessionCsrf maintCtx = loginUser(maintEmail, pass);
        SessionCsrf admCtx = loginUser(admEmail, pass);

        // Reporter creates complaint & voter votes
        MockMultipartFile beforePhoto = new MockMultipartFile("photo", "before.jpg", "image/jpeg", createImageBytes("jpg", Color.RED));
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(beforePhoto)
                        .session(repCtx.session()).header(repCtx.headerName(), repCtx.token())
                        .param("title", "Damaged fan").param("description", "Fan not spinning")
                        .param("location", "Classroom 301").param("categoryId", powerCat.getId().toString()))
                .andExpect(status().isCreated())
                .andReturn();
        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(voterCtx.session()).header(voterCtx.headerName(), voterCtx.token()))
                .andExpect(status().isCreated());

        // Before resolution, after-photo returns 404
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(repCtx.session()))
                .andExpect(status().isNotFound());

        // ASSIGNED cannot be resolved directly -> 409
        MockMultipartFile afterPhoto = new MockMultipartFile("photo", "after.png", "image/png", createImageBytes("png", Color.GREEN));
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(afterPhoto)
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .param("resolutionNote", "Repaired"))
                .andExpect(status().isConflict());

        // Acknowledge (ASSIGNED -> IN_PROGRESS)
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isOk());

        // Preserve escalatedAt if set earlier
        Complaint inProgress = complaintRepository.findById(complaintId).orElseThrow();
        Instant escalatedTime = Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        inProgress.setEscalatedAt(escalatedTime);
        complaintRepository.saveAndFlush(inProgress);
        Instant firstRespBefore = inProgress.getFirstResponseAt();
        String beforePath = inProgress.getBeforePhotoPath();

        // Resolve IN_PROGRESS complaint (without requiring expectedResolutionAt)
        MvcResult resolveRes = mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(afterPhoto)
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .param("resolutionNote", "  Replaced the damaged fan capacitor and tested.  ")
                        .param("status", "CLOSED")
                        .param("departmentId", maintenance.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionNote").value("Replaced the damaged fan capacitor and tested."))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty())
                .andExpect(jsonPath("$.closedAt").doesNotExist())
                .andExpect(jsonPath("$.afterPhotoUrl").value("/api/complaints/" + complaintId + "/after-photo"))
                .andExpect(jsonPath("$.beforePhotoUrl").value("/api/complaints/" + complaintId + "/photo"))
                .andExpect(jsonPath("$.voteCount").value(1))
                .andExpect(jsonPath("$.affectedUserCount").value(2))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andReturn();

        assertThat(resolveRes.getResponse().getContentAsString()).doesNotContain("complaints/after/");

        Complaint resolved = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(resolved.getAfterPhotoPath()).startsWith("complaints/after/").endsWith(".png");
        assertThat(resolved.getBeforePhotoPath()).isEqualTo(beforePath);
        assertThat(resolved.getFirstResponseAt()).isEqualTo(firstRespBefore);
        assertThat(resolved.getEscalatedAt()).isEqualTo(escalatedTime);
        assertThat(Files.exists(tempUploadDir.resolve(resolved.getAfterPhotoPath()))).isTrue();
        assertThat(Files.exists(tempUploadDir.resolve(resolved.getBeforePhotoPath()))).isTrue();

        // History has REPORTED, ASSIGNED, ACKNOWLEDGED, RESOLVED
        List<ComplaintHistory> history = complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId);
        assertThat(history).hasSize(4);
        assertThat(history.get(3).getAction()).isEqualTo(ComplaintAction.RESOLVED);
        assertThat(history.get(3).getOldStatus()).isEqualTo(ComplaintStatus.IN_PROGRESS);
        assertThat(history.get(3).getNewStatus()).isEqualTo(ComplaintStatus.RESOLVED);

        // After-photo access: reporter, assigned official, admin succeed; others 404; unauthenticated 401
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(repCtx.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(elecCtx.session())).andExpect(status().isOk());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(admCtx.session())).andExpect(status().isOk());

        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(otherStuCtx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(voterCtx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(maintCtx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo")).andExpect(status().isUnauthorized());

        // Before-photo still works independently
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(repCtx.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"));

        // Post-resolution regressions: repeated resolve/ack/expected-resolution -> 409, voting -> 409, /discover excludes, /voted shows RESOLVED
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(afterPhoto).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .param("resolutionNote", "Second try"))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", Instant.now().plus(2, ChronoUnit.DAYS).toString()))))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/complaints/" + complaintId + "/votes")
                        .session(voterCtx.session()).header(voterCtx.headerName(), voterCtx.token()))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/complaints/discover").session(otherStuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/complaints/voted").session(voterCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("RESOLVED"))
                .andExpect(jsonPath("$[0].resolutionNote").doesNotExist())
                .andExpect(jsonPath("$[0].afterPhotoUrl").doesNotExist());

        // Missing physical after-photo file returns 404 safely
        Files.deleteIfExists(tempUploadDir.resolve(resolved.getAfterPhotoPath()));
        mockMvc.perform(get("/api/complaints/" + complaintId + "/after-photo").session(repCtx.session()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldValidateResolveInputsRolesCsrfAndRollbackOnHistoryFailure() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);

        String repEmail = uniqueEmail("val_rep");
        String elecEmail = uniqueEmail("val_elec");
        String admEmail = uniqueEmail("val_adm");

        User rep = userRepository.saveAndFlush(new User("Rep", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Elec", elecEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Adm", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        Complaint c = new Complaint("Fan", "Desc", "Loc", rep, powerCat, electrical, "complaints/before/b.jpg");
        c.setStatus(ComplaintStatus.IN_PROGRESS);
        c.setPriority(ComplaintPriority.MEDIUM);
        c.setFirstResponseAt(Instant.now());
        c = complaintRepository.saveAndFlush(c);
        Long complaintId = c.getId();

        SessionCsrf repCtx = loginUser(repEmail, pass);
        SessionCsrf elecCtx = loginUser(elecEmail, pass);
        SessionCsrf admCtx = loginUser(admEmail, pass);

        MockMultipartFile validJpg = new MockMultipartFile("photo", "a.jpg", "image/jpeg", createImageBytes("jpg", Color.BLUE));

        // Missing CSRF -> 403; Student & Admin -> 403
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(elecCtx.session()).param("resolutionNote", "Fixed"))
                .andExpect(status().isForbidden());
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(repCtx.session()).header(repCtx.headerName(), repCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isForbidden());
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(admCtx.session()).header(admCtx.headerName(), admCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isForbidden());

        // Blank, oversized note, multiple photos, fake image -> 400 / 415
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "   "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "x".repeat(2001)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isBadRequest());

        // REPORTED, CLOSED, and REOPENED cannot be resolved -> 409
        for (ComplaintStatus invalidStatus : List.of(ComplaintStatus.REPORTED, ComplaintStatus.CLOSED, ComplaintStatus.REOPENED)) {
            c.setStatus(invalidStatus);
            complaintRepository.saveAndFlush(c);
            mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                            .file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "Fixed"))
                    .andExpect(status().isConflict());
        }
        c.setStatus(ComplaintStatus.IN_PROGRESS);
        complaintRepository.saveAndFlush(c);

        // Inactive department official denied (409) & deactivated official denied (401)
        Department inactiveDept = new Department("InactiveRes-" + UUID.randomUUID().toString().substring(0, 6), "Inactive");
        inactiveDept.setActive(false);
        inactiveDept = departmentRepository.saveAndFlush(inactiveDept);
        tempDeptId = inactiveDept.getId();
        String inactOffEmail = uniqueEmail("inact_res_off");
        userRepository.saveAndFlush(new User("Inact Off", inactOffEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, inactiveDept));
        SessionCsrf inactCtx = loginUser(inactOffEmail, pass);
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(inactCtx.session()).header(inactCtx.headerName(), inactCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isConflict());

        User elecUser = userRepository.findByEmail(elecEmail).orElseThrow();
        elecUser.setActive(false);
        userRepository.saveAndFlush(elecUser);
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isUnauthorized());
        elecUser.setActive(true);
        userRepository.saveAndFlush(elecUser);
        elecCtx = loginUser(elecEmail, pass);

        MockMultipartFile fakeJpg = new MockMultipartFile("photo", "fake.jpg", "image/jpeg", "not an image".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(fakeJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isUnsupportedMediaType());

        // Rollback on history save failure deletes newly uploaded after-photo
        doAnswer(inv -> {
            throw new RuntimeException("Simulated resolve history failure");
        }).when(complaintHistoryRepository).saveAndFlush(any());

        mockMvc.perform(putMultipart("/api/department/complaints/" + complaintId + "/resolve")
                        .file(validJpg).session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()).param("resolutionNote", "Fixed"))
                .andExpect(status().isInternalServerError());
        reset(complaintHistoryRepository);

        Complaint afterRollback = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(afterRollback.getStatus()).isEqualTo(ComplaintStatus.IN_PROGRESS);
        assertThat(afterRollback.getAfterPhotoPath()).isNull();
        assertThat(afterRollback.getResolutionNote()).isNull();
        assertThat(afterRollback.getResolvedAt()).isNull();
        Path afterDir = tempUploadDir.resolve("complaints").resolve("after");
        long afterFiles = Files.exists(afterDir) ? Files.list(afterDir).count() : 0L;
        assertThat(afterFiles).isZero();
    }

    @Test
    void shouldAllowOnlyOneConcurrentResolutionAndHandleConcurrentVoteAndResolution() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);

        String repEmail = uniqueEmail("cr_rep");
        String voterEmail = uniqueEmail("cr_voter");
        String elec1Email = uniqueEmail("cr_e1");
        String elec2Email = uniqueEmail("cr_e2");

        User rep = userRepository.saveAndFlush(new User("Rep", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Voter", voterEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Elec1", elec1Email, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Elec2", elec2Email, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));

        Complaint c1 = new Complaint("Concurrent Resolve", "Desc", "Loc", rep, powerCat, electrical, "complaints/before/b1.jpg");
        c1.setStatus(ComplaintStatus.IN_PROGRESS);
        c1.setFirstResponseAt(Instant.now());
        c1 = complaintRepository.saveAndFlush(c1);
        Long id1 = c1.getId();

        byte[] jpgBytes = createImageBytes("jpg", Color.MAGENTA);
        ResolveComplaintRequest req1 = new ResolveComplaintRequest();
        req1.setResolutionNote("Fixed by official 1");
        ResolveComplaintRequest req2 = new ResolveComplaintRequest();
        req2.setResolutionNote("Fixed by official 2");

        CountDownLatch ready1 = new CountDownLatch(2);
        CountDownLatch start1 = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Future<Boolean> f1 = pool.submit(() -> {
            ready1.countDown();
            start1.await();
            try {
                departmentComplaintService.resolveComplaint(
                        id1, req1, new MockMultipartFile("photo", "r1.jpg", "image/jpeg", jpgBytes), elec1Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        Future<Boolean> f2 = pool.submit(() -> {
            ready1.countDown();
            start1.await();
            try {
                departmentComplaintService.resolveComplaint(
                        id1, req2, new MockMultipartFile("photo", "r2.jpg", "image/jpeg", jpgBytes), elec2Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        ready1.await();
        start1.countDown();
        boolean w1 = f1.get();
        boolean w2 = f2.get();
        assertThat(w1 ^ w2).isTrue();

        Path afterDir = tempUploadDir.resolve("complaints").resolve("after");
        assertThat(Files.list(afterDir).count()).isEqualTo(1L);
        assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(id1)).hasSize(1);
        Complaint finalC1 = complaintRepository.findById(id1).orElseThrow();
        assertThat(finalC1.getResolutionNote()).isEqualTo(w1 ? "Fixed by official 1" : "Fixed by official 2");
        assertThat(finalC1.getResolvedAt()).isNotNull();

        // Concurrent vote + resolution on c2 -> valid final state
        Complaint c2 = new Complaint("Concurrent Vote Resolve", "Desc", "Loc", rep, powerCat, electrical, "complaints/before/b2.jpg");
        c2.setStatus(ComplaintStatus.IN_PROGRESS);
        c2.setFirstResponseAt(Instant.now());
        c2 = complaintRepository.saveAndFlush(c2);
        Long id2 = c2.getId();

        CountDownLatch ready2 = new CountDownLatch(2);
        CountDownLatch start2 = new CountDownLatch(1);
        Future<Boolean> voteFuture = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            try {
                complaintVoteService.castVote(id2, voterEmail);
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        Future<Boolean> resolveFuture = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            try {
                departmentComplaintService.resolveComplaint(
                        id2, req1, new MockMultipartFile("photo", "r3.jpg", "image/jpeg", jpgBytes), elec1Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        ready2.await();
        start2.countDown();
        boolean voteOk = voteFuture.get();
        boolean resolveOk = resolveFuture.get();
        pool.shutdown();

        assertThat(resolveOk).isTrue();
        assertThat(complaintVoteRepository.countByComplaintId(id2)).isEqualTo(voteOk ? 1L : 0L);
    }
}
