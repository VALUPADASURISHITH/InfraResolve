package com.infraresolve.voting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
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
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SameIssueVotingIntegrationTest {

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

    @Autowired
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private ComplaintVoteService complaintVoteService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanUp() throws Exception {
        complaintVoteRepository.deleteAll();
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
        Path beforeDir = tempUploadDir.resolve("complaints").resolve("before");
        if (Files.exists(beforeDir)) {
            try (var stream = Files.list(beforeDir)) {
                for (Path p : stream.toList()) {
                    Files.deleteIfExists(p);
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

    private byte[] createImageBytes() throws Exception {
        BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.ORANGE);
            g.fillRect(0, 0, 12, 12);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        return baos.toByteArray();
    }

    private Complaint saveComplaint(
            String title,
            String location,
            User reporter,
            Category category,
            Department dept,
            ComplaintStatus status) {
        Complaint c = new Complaint(title, "Detailed description", location, reporter, category, dept, "complaints/before/x.jpg");
        c.setStatus(status);
        c.setPriority(ComplaintPriority.MEDIUM);
        return complaintRepository.saveAndFlush(c);
    }

    @Test
    void shouldDiscoverActiveComplaintsSafelyWithFiltersAndMaxLimit() throws Exception {
        String pass = "Password123!";
        Department it = departmentRepository.findByName("IT Support").orElseThrow();
        Department elec = departmentRepository.findByName("Electrical").orElseThrow();
        Category wifiCat = categoryRepository.findByDepartmentId(it.getId()).get(0);
        Category powerCat = categoryRepository.findByDepartmentId(elec.getId()).get(0);

        String stu1Email = uniqueEmail("disc_stu1");
        String stfEmail = uniqueEmail("disc_stf");
        String offEmail = uniqueEmail("disc_off");
        String admEmail = uniqueEmail("disc_adm");

        User stu1 = userRepository.saveAndFlush(new User("Reporter One", stu1Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Staff User", stfEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Official", offEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, it));
        userRepository.saveAndFlush(new User("Admin", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        // Unauthenticated, Official, Admin denied
        mockMvc.perform(get("/api/complaints/discover")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/complaints/discover").session(loginUser(offEmail, pass).session())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/complaints/discover").session(loginUser(admEmail, pass).session())).andExpect(status().isForbidden());

        SessionCsrf stuCtx = loginUser(stu1Email, pass);
        SessionCsrf stfCtx = loginUser(stfEmail, pass);

        // Empty list initially
        mockMvc.perform(get("/api/complaints/discover").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Create active, reopened, resolved, closed complaints
        Complaint activeWifi = saveComplaint("Wi-Fi down in Block A", "Hostel Block A", stu1, wifiCat, it, ComplaintStatus.ASSIGNED);
        Complaint reopenedPower = saveComplaint("Socket sparking", "Lab 2", stu1, powerCat, elec, ComplaintStatus.REOPENED);
        saveComplaint("Resolved Wi-Fi", "Hostel Block A", stu1, wifiCat, it, ComplaintStatus.RESOLVED);
        saveComplaint("Closed Power", "Lab 2", stu1, powerCat, elec, ComplaintStatus.CLOSED);

        // Staff discovers active & reopened only, privacy-safe fields only
        MvcResult discRes = mockMvc.perform(get("/api/complaints/discover").session(stfCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(reopenedPower.getId()))
                .andExpect(jsonPath("$[1].id").value(activeWifi.getId()))
                .andExpect(jsonPath("$[1].reportedByMe").value(false))
                .andExpect(jsonPath("$[1].votedByMe").value(false))
                .andExpect(jsonPath("$[1].reporterId").doesNotExist())
                .andExpect(jsonPath("$[1].reporterName").doesNotExist())
                .andExpect(jsonPath("$[1].description").doesNotExist())
                .andExpect(jsonPath("$[1].beforePhotoUrl").doesNotExist())
                .andReturn();

        assertThat(discRes.getResponse().getContentAsString()).doesNotContain("Reporter One");

        // Reporter sees reportedByMe = true
        mockMvc.perform(get("/api/complaints/discover").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportedByMe").value(true));

        // Filters: categoryId, case-insensitive location, keyword, combined, blank
        mockMvc.perform(get("/api/complaints/discover?categoryId=" + wifiCat.getId() + "&location=hostel&keyword=wi-fi")
                        .session(stfCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(activeWifi.getId()));

        mockMvc.perform(get("/api/complaints/discover?location=   &keyword=   ").session(stfCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Literal % and _ wildcards must not match arbitrary characters
        Complaint literalTest = saveComplaint("100% packet loss", "Room_A", stu1, wifiCat, it, ComplaintStatus.ASSIGNED);
        saveComplaint("1000 packets", "RoomXA", stu1, wifiCat, it, ComplaintStatus.ASSIGNED);
        mockMvc.perform(get("/api/complaints/discover?keyword=100%&location=Room_A").session(stfCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(literalTest.getId()));

        // Invalid categoryId & oversized filters rejected
        mockMvc.perform(get("/api/complaints/discover?categoryId=0").session(stfCtx.session())).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/complaints/discover?location=" + "a".repeat(256)).session(stfCtx.session())).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/complaints/discover?keyword=" + "k".repeat(151)).session(stfCtx.session())).andExpect(status().isBadRequest());

        // Max 100 results enforced
        for (int i = 0; i < 103; i++) {
            saveComplaint("Bulk " + i, "Campus", stu1, wifiCat, it, ComplaintStatus.ASSIGNED);
        }
        mockMvc.perform(get("/api/complaints/discover").session(stfCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(100));
    }

    @Test
    void shouldVoteWithdrawTrackVotedAndProtectPrivacyAndStatusRules() throws Exception {
        String pass = "Password123!";
        Department it = departmentRepository.findByName("IT Support").orElseThrow();
        Category wifiCat = categoryRepository.findByDepartmentId(it.getId()).get(0);

        String repEmail = uniqueEmail("v_rep");
        String stuEmail = uniqueEmail("v_stu");
        String stfEmail = uniqueEmail("v_stf");
        String offEmail = uniqueEmail("v_off");

        User reporter = userRepository.saveAndFlush(new User("Reporter", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        User voterStu = userRepository.saveAndFlush(new User("Voter Stu", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Voter Stf", stfEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Official", offEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, it));

        SessionCsrf repCtx = loginUser(repEmail, pass);
        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        SessionCsrf stfCtx = loginUser(stfEmail, pass);
        SessionCsrf offCtx = loginUser(offEmail, pass);

        // Create active complaint via HTTP
        MockMultipartFile jpeg = new MockMultipartFile("photo", "w.jpg", "image/jpeg", createImageBytes());
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(repCtx.session()).header(repCtx.headerName(), repCtx.token())
                        .param("title", "Wi-Fi slow").param("description", "Slow speed").param("location", "Hostel A")
                        .param("categoryId", wifiCat.getId().toString()))
                .andExpect(status().isCreated())
                .andReturn();
        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Missing CSRF rejected; Official rejected; Nonexistent complaint 404
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes").session(stuCtx.session())).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes").session(offCtx.session()).header(offCtx.headerName(), offCtx.token())).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/complaints/9999999/votes").session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())).andExpect(status().isNotFound());

        // Self-vote -> 409
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(repCtx.session()).header(repCtx.headerName(), repCtx.token()))
                .andExpect(status().isConflict());

        // Student & Staff vote -> 201
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.complaintId").value(complaintId))
                .andExpect(jsonPath("$.voteCount").value(1))
                .andExpect(jsonPath("$.affectedUserCount").value(2))
                .andExpect(jsonPath("$.votedByMe").value(true));

        // Duplicate vote -> 409
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(stfCtx.session()).header(stfCtx.headerName(), stfCtx.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.voteCount").value(2))
                .andExpect(jsonPath("$.affectedUserCount").value(3));

        // Voting does not create history or change status/priority/firstResponseAt
        assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId)).hasSize(2);
        Complaint afterVotes = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(afterVotes.getStatus()).isEqualTo(ComplaintStatus.ASSIGNED);
        assertThat(afterVotes.getPriority()).isEqualTo(ComplaintPriority.MEDIUM);
        assertThat(afterVotes.getFirstResponseAt()).isNull();

        // Privacy regression: voter still gets 404 on private detail, photo, history
        mockMvc.perform(get("/api/complaints/" + complaintId).session(stuCtx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(stuCtx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/history").session(stuCtx.session())).andExpect(status().isNotFound());

        // My voted complaints lists it
        mockMvc.perform(get("/api/complaints/voted").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(complaintId))
                .andExpect(jsonPath("$[0].votedByMe").value(true));

        // Withdraw vote -> 200, counts decrease, excluded from /voted
        mockMvc.perform(delete("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voteCount").value(1))
                .andExpect(jsonPath("$.affectedUserCount").value(2))
                .andExpect(jsonPath("$.votedByMe").value(false));

        // Removing nonexistent vote -> 404
        mockMvc.perform(delete("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/complaints/voted").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Re-vote succeeds while active
        mockMvc.perform(post("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isCreated());

        // RESOLVED & CLOSED reject voting and vote removal, but remain in /voted
        afterVotes.setStatus(ComplaintStatus.RESOLVED);
        complaintRepository.saveAndFlush(afterVotes);
        mockMvc.perform(delete("/api/complaints/" + complaintId + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/complaints/voted").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        Complaint closedComplaint = saveComplaint("Closed", "Loc", reporter, wifiCat, it, ComplaintStatus.CLOSED);
        mockMvc.perform(post("/api/complaints/" + closedComplaint.getId() + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isConflict());

        // REOPENED accepts voting
        Complaint reopenedComplaint = saveComplaint("Reopened", "Loc", reporter, wifiCat, it, ComplaintStatus.REOPENED);
        mockMvc.perform(post("/api/complaints/" + reopenedComplaint.getId() + "/votes")
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token()))
                .andExpect(status().isCreated());

        // Deactivated user loses access
        voterStu.setActive(false);
        userRepository.saveAndFlush(voterStu);
        mockMvc.perform(get("/api/complaints/discover").session(stuCtx.session())).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldSortDepartmentAndAdminComplaintsByVotesAndPreserveTieBreaking() throws Exception {
        String pass = "Password123!";
        Department it = departmentRepository.findByName("IT Support").orElseThrow();
        Category wifiCat = categoryRepository.findByDepartmentId(it.getId()).get(0);

        String repEmail = uniqueEmail("sort_rep");
        String v1Email = uniqueEmail("sort_v1");
        String v2Email = uniqueEmail("sort_v2");
        String offEmail = uniqueEmail("sort_off");
        String admEmail = uniqueEmail("sort_adm");

        User rep = userRepository.saveAndFlush(new User("Rep", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("V1", v1Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("V2", v2Email, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Off", offEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, it));
        userRepository.saveAndFlush(new User("Adm", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        Complaint c1 = saveComplaint("First Low Votes", "Loc", rep, wifiCat, it, ComplaintStatus.ASSIGNED);
        Complaint c2 = saveComplaint("Second High Votes", "Loc", rep, wifiCat, it, ComplaintStatus.ASSIGNED);
        Complaint c3 = saveComplaint("Third Zero Votes", "Loc", rep, wifiCat, it, ComplaintStatus.ASSIGNED);

        complaintVoteService.castVote(c1.getId(), v1Email);
        complaintVoteService.castVote(c2.getId(), v1Email);
        complaintVoteService.castVote(c2.getId(), v2Email);

        SessionCsrf offCtx = loginUser(offEmail, pass);
        SessionCsrf admCtx = loginUser(admEmail, pass);

        // Default newest: c3, c2, c1
        mockMvc.perform(get("/api/department/complaints").session(offCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(c3.getId()))
                .andExpect(jsonPath("$[1].id").value(c2.getId()))
                .andExpect(jsonPath("$[2].id").value(c1.getId()));

        // most-voted: c2 (2), c1 (1), c3 (0)
        mockMvc.perform(get("/api/department/complaints?status=ASSIGNED&sort=most-voted").session(offCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(c2.getId()))
                .andExpect(jsonPath("$[0].voteCount").value(2))
                .andExpect(jsonPath("$[0].affectedUserCount").value(3))
                .andExpect(jsonPath("$[1].id").value(c1.getId()))
                .andExpect(jsonPath("$[2].id").value(c3.getId()));

        // Admin most-voted
        mockMvc.perform(get("/api/admin/complaints?categoryId=" + wifiCat.getId() + "&sort=most-voted").session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(c2.getId()))
                .andExpect(jsonPath("$[0].priority").value("MEDIUM"));

        // Invalid sort -> 400
        mockMvc.perform(get("/api/department/complaints?sort=invalid").session(offCtx.session())).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/complaints?sort=invalid").session(admCtx.session())).andExpect(status().isBadRequest());
    }

    @Test
    void shouldHandleConcurrentDuplicateAndMultiUserVotesSafely() throws Exception {
        String pass = "Password123!";
        Department it = departmentRepository.findByName("IT Support").orElseThrow();
        Category wifiCat = categoryRepository.findByDepartmentId(it.getId()).get(0);

        String repEmail = uniqueEmail("c_rep");
        String u1Email = uniqueEmail("c_u1");
        String u2Email = uniqueEmail("c_u2");
        User rep = userRepository.saveAndFlush(new User("Rep", repEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("U1", u1Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("U2", u2Email, passwordEncoder.encode(pass), Role.STAFF, null));

        Complaint complaint = saveComplaint("Concurrent Vote", "Lab", rep, wifiCat, it, ComplaintStatus.ASSIGNED);

        // 1. Two simultaneous votes by same user -> exactly 1 succeeds
        CountDownLatch ready1 = new CountDownLatch(2);
        CountDownLatch start1 = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<Boolean> dupTask = () -> {
            ready1.countDown();
            start1.await();
            try {
                complaintVoteService.castVote(complaint.getId(), u1Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        };

        Future<Boolean> r1 = pool.submit(dupTask);
        Future<Boolean> r2 = pool.submit(dupTask);
        ready1.await();
        start1.countDown();
        assertThat(r1.get() ^ r2.get()).isTrue();
        assertThat(complaintVoteRepository.countByComplaintId(complaint.getId())).isEqualTo(1L);

        // 2. Simultaneous votes by different users on another complaint preserve both votes
        Complaint complaint2 = saveComplaint("Concurrent Multi-User", "Lab 2", rep, wifiCat, it, ComplaintStatus.ASSIGNED);
        CountDownLatch readyMulti = new CountDownLatch(2);
        CountDownLatch startMulti = new CountDownLatch(1);
        Future<Boolean> m1 = pool.submit(() -> {
            readyMulti.countDown();
            startMulti.await();
            complaintVoteService.castVote(complaint2.getId(), u1Email);
            return true;
        });
        Future<Boolean> m2 = pool.submit(() -> {
            readyMulti.countDown();
            startMulti.await();
            complaintVoteService.castVote(complaint2.getId(), u2Email);
            return true;
        });
        readyMulti.await();
        startMulti.countDown();
        assertThat(m1.get()).isTrue();
        assertThat(m2.get()).isTrue();
        assertThat(complaintVoteRepository.countByComplaintId(complaint2.getId())).isEqualTo(2L);

        // 3. Simultaneous vote by u2 + removal by u1 on first complaint -> consistent state
        CountDownLatch ready2 = new CountDownLatch(2);
        CountDownLatch start2 = new CountDownLatch(1);
        Future<Boolean> addU2 = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            complaintVoteService.castVote(complaint.getId(), u2Email);
            return true;
        });
        Future<Boolean> remU1 = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            complaintVoteService.removeVote(complaint.getId(), u1Email);
            return true;
        });
        ready2.await();
        start2.countDown();
        assertThat(addU2.get()).isTrue();
        assertThat(remU1.get()).isTrue();
        pool.shutdown();

        assertThat(complaintVoteRepository.countByComplaintId(complaint.getId())).isEqualTo(1L);
    }
}
