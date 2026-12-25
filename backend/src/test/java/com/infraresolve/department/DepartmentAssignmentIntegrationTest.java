package com.infraresolve.department;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.service.DepartmentComplaintService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DepartmentAssignmentIntegrationTest {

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

    @MockitoSpyBean
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private DepartmentComplaintService departmentComplaintService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long tempCategoryId;
    private Long tempDepartmentId;

    @AfterEach
    void cleanUp() throws Exception {
        reset(complaintHistoryRepository);
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
        if (tempCategoryId != null) {
            categoryRepository.deleteById(tempCategoryId);
            tempCategoryId = null;
        }
        if (tempDepartmentId != null) {
            departmentRepository.deleteById(tempDepartmentId);
            tempDepartmentId = null;
        }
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
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.CYAN);
            g.fillRect(0, 0, 16, 16);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        return baos.toByteArray();
    }

    @Test
    void shouldRejectInactiveDepartmentOnCreationWithConflictAndNoOrphanPhoto() throws Exception {
        String pass = "Password123!";
        String stuEmail = uniqueEmail("inactivedeptstu");
        userRepository.saveAndFlush(new User("Student", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));

        Department inactiveDept = new Department("Inactive-" + UUID.randomUUID().toString().substring(0, 6), "Inactive");
        inactiveDept.setActive(false);
        inactiveDept = departmentRepository.saveAndFlush(inactiveDept);
        tempDepartmentId = inactiveDept.getId();

        Category cat = new Category("CatForInactive-" + UUID.randomUUID().toString().substring(0, 6), "Desc", inactiveDept);
        cat = categoryRepository.saveAndFlush(cat);
        tempCategoryId = cat.getId();

        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        MockMultipartFile jpeg = new MockMultipartFile("photo", "test.jpg", "image/jpeg", createImageBytes());

        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Test")
                        .param("description", "Desc")
                        .param("location", "Room 101")
                        .param("categoryId", cat.getId().toString()))
                .andExpect(status().isConflict());

        assertThat(complaintRepository.count()).isZero();
        Path beforeDir = tempUploadDir.resolve("complaints").resolve("before");
        long fileCount = Files.exists(beforeDir) ? Files.list(beforeDir).count() : 0L;
        assertThat(fileCount).isZero();
    }

    @Test
    void shouldListDepartmentComplaintsWithRoleAndStatusFiltersAndInactiveDepartmentCheck() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department maintenance = departmentRepository.findByName("Maintenance").orElseThrow();

        Department inactiveDept = new Department("InactiveDept-" + UUID.randomUUID().toString().substring(0, 6), "Inactive");
        inactiveDept.setActive(false);
        inactiveDept = departmentRepository.saveAndFlush(inactiveDept);
        tempDepartmentId = inactiveDept.getId();

        String stuEmail = uniqueEmail("dlist_stu");
        String admEmail = uniqueEmail("dlist_adm");
        String elecEmail = uniqueEmail("dlist_elec");
        String maintEmail = uniqueEmail("dlist_maint");
        String inactEmail = uniqueEmail("dlist_inact");

        userRepository.saveAndFlush(new User("Stu", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Adm", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));
        userRepository.saveAndFlush(new User("Elec", elecEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Maint", maintEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, maintenance));
        userRepository.saveAndFlush(new User("Inact", inactEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, inactiveDept));

        // Unauthenticated, Student, Admin denied
        mockMvc.perform(get("/api/department/complaints")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/department/complaints").session(loginUser(stuEmail, pass).session())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/department/complaints").session(loginUser(admEmail, pass).session())).andExpect(status().isForbidden());

        // Inactive department official denied (409) on both /api/department/** and /api/complaints/**
        SessionCsrf inactCtx = loginUser(inactEmail, pass);
        mockMvc.perform(get("/api/department/complaints").session(inactCtx.session()))
                .andExpect(status().isConflict());

        // Empty list initially for Maintenance
        SessionCsrf maintCtx = loginUser(maintEmail, pass);
        mockMvc.perform(get("/api/department/complaints").session(maintCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Student creates two Electrical complaints
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);
        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        MockMultipartFile jpeg = new MockMultipartFile("photo", "p.jpg", "image/jpeg", createImageBytes());

        MvcResult r1 = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "First").param("description", "D1").param("location", "L1")
                        .param("categoryId", powerCat.getId().toString()))
                .andExpect(status().isCreated()).andReturn();
        Long id1 = objectMapper.readTree(r1.getResponse().getContentAsString()).get("id").asLong();

        MvcResult r2 = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Second").param("description", "D2").param("location", "L2")
                        .param("categoryId", powerCat.getId().toString()))
                .andExpect(status().isCreated()).andReturn();
        Long id2 = objectMapper.readTree(r2.getResponse().getContentAsString()).get("id").asLong();

        SessionCsrf elecCtx = loginUser(elecEmail, pass);
        mockMvc.perform(get("/api/department/complaints").session(elecCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(id2))
                .andExpect(jsonPath("$[1].id").value(id1));

        mockMvc.perform(get("/api/department/complaints?status=ASSIGNED").session(elecCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/department/complaints?status=INVALID").session(elecCtx.session()))
                .andExpect(status().isBadRequest());

        // Maintenance still sees 0; inactive official denied on complaint detail/photo/history (409)
        mockMvc.perform(get("/api/department/complaints").session(maintCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/complaints/" + id1).session(inactCtx.session())).andExpect(status().isConflict());
        mockMvc.perform(get("/api/complaints/" + id1 + "/photo").session(inactCtx.session())).andExpect(status().isConflict());
        mockMvc.perform(get("/api/complaints/" + id1 + "/history").session(inactCtx.session())).andExpect(status().isConflict());
    }

    @Test
    void shouldAcknowledgeAndSetExpectedResolutionWithHistoryValidationAndRollback() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department maintenance = departmentRepository.findByName("Maintenance").orElseThrow();
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);

        String stuEmail = uniqueEmail("ack_stu");
        String elecEmail = uniqueEmail("ack_elec");
        String maintEmail = uniqueEmail("ack_maint");

        userRepository.saveAndFlush(new User("Stu", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Elec", elecEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Maint", maintEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, maintenance));

        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        SessionCsrf elecCtx = loginUser(elecEmail, pass);
        SessionCsrf maintCtx = loginUser(maintEmail, pass);

        MockMultipartFile jpeg = new MockMultipartFile("photo", "p.jpg", "image/jpeg", createImageBytes());
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Fuse blown").param("description", "Main fuse").param("location", "Block B")
                        .param("categoryId", powerCat.getId().toString()))
                .andExpect(status().isCreated()).andReturn();
        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Missing CSRF rejected
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()))
                .andExpect(status().isForbidden());

        // Another department official gets 404
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(maintCtx.session()).header(maintCtx.headerName(), maintCtx.token()))
                .andExpect(status().isNotFound());

        // Nonexistent complaint gets 404
        mockMvc.perform(put("/api/department/complaints/9999999/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isNotFound());

        // Expected resolution before acknowledge (ASSIGNED != IN_PROGRESS) -> 409
        Instant future1 = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", future1.toString()))))
                .andExpect(status().isConflict());

        // Rollback test on acknowledge history failure
        doThrow(new RuntimeException("Simulated ack history failure"))
                .when(complaintHistoryRepository).saveAndFlush(any());
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isInternalServerError());
        reset(complaintHistoryRepository);

        Complaint stillAssigned = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(stillAssigned.getStatus()).isEqualTo(ComplaintStatus.ASSIGNED);
        assertThat(stillAssigned.getFirstResponseAt()).isNull();

        // Valid acknowledge
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.firstResponseAt").isNotEmpty());

        // Repeated acknowledge -> 409
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/acknowledge")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token()))
                .andExpect(status().isConflict());

        // Invalid / missing / past expected resolution -> 400
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        Instant past = Instant.now().minus(1, ChronoUnit.DAYS);
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", past.toString()))))
                .andExpect(status().isBadRequest());

        // Valid expected resolution date set and updated
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", future1.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.firstResponseAt").isNotEmpty())
                .andExpect(jsonPath("$.expectedResolutionAt").value(future1.toString()));

        Instant future2 = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", future2.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expectedResolutionAt").value(future2.toString()));

        // Rollback test on expected resolution history failure
        doThrow(new RuntimeException("Simulated expected-date history failure"))
                .when(complaintHistoryRepository).saveAndFlush(any());
        Instant future3 = Instant.now().plus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        mockMvc.perform(put("/api/department/complaints/" + complaintId + "/expected-resolution")
                        .session(elecCtx.session()).header(elecCtx.headerName(), elecCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("expectedResolutionAt", future3.toString()))))
                .andExpect(status().isInternalServerError());
        reset(complaintHistoryRepository);

        Complaint afterRollback = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(afterRollback.getExpectedResolutionAt()).isEqualTo(future2);

        List<ComplaintHistory> history = complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId);
        assertThat(history).hasSize(5); // REPORTED, ASSIGNED, ACKNOWLEDGED, EXPECTED_DATE_UPDATED x2
        assertThat(history.get(2).getAction()).isEqualTo(ComplaintAction.ACKNOWLEDGED);
        assertThat(history.get(4).getAction()).isEqualTo(ComplaintAction.EXPECTED_DATE_UPDATED);
        assertThat(history.get(4).getNote()).contains(future1.toString()).contains(future2.toString());
    }

    @Test
    void shouldAllowOnlyOneConcurrentAcknowledgmentWithoutDuplicateHistory() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category powerCat = categoryRepository.findByDepartmentId(electrical.getId()).get(0);

        String stuEmail = uniqueEmail("conc_stu");
        String elec1Email = uniqueEmail("conc_elec1");
        String elec2Email = uniqueEmail("conc_elec2");

        userRepository.saveAndFlush(new User("Stu", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Elec1", elec1Email, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Elec2", elec2Email, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));

        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        MockMultipartFile jpeg = new MockMultipartFile("photo", "p.jpg", "image/jpeg", createImageBytes());
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Concurrent Ack").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", powerCat.getId().toString()))
                .andExpect(status().isCreated()).andReturn();
        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<Boolean> task1 = () -> {
            ready.countDown();
            start.await();
            try {
                departmentComplaintService.acknowledgeComplaint(complaintId, elec1Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Callable<Boolean> task2 = () -> {
            ready.countDown();
            start.await();
            try {
                departmentComplaintService.acknowledgeComplaint(complaintId, elec2Email);
                return true;
            } catch (Exception ex) {
                return false;
            }
        };

        Future<Boolean> f1 = pool.submit(task1);
        Future<Boolean> f2 = pool.submit(task2);
        ready.await();
        start.countDown();

        boolean s1 = f1.get();
        boolean s2 = f2.get();
        pool.shutdown();

        assertThat(s1 ^ s2).isTrue();
        List<ComplaintHistory> history = complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId);
        long ackCount = history.stream().filter(h -> h.getAction() == ComplaintAction.ACKNOWLEDGED).count();
        assertThat(ackCount).isEqualTo(1L);
    }
}
