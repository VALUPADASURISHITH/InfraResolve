package com.infraresolve.complaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import java.util.concurrent.atomic.AtomicInteger;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.entity.Category;
import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.CategoryRepository;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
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
class ComplaintIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    private Long createdInactiveCategoryId;

    @AfterEach
    void cleanUp() throws Exception {
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
        if (createdInactiveCategoryId != null) {
            categoryRepository.deleteById(createdInactiveCategoryId);
            createdInactiveCategoryId = null;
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

    private byte[] createImageBytes(String format) throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.GREEN);
            g.fillRect(0, 0, 16, 16);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, format, baos);
        return baos.toByteArray();
    }

    @Test
    void shouldRetrieveActiveCategoriesSortedForAuthenticatedUsersOnly() throws Exception {
        mockMvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());

        Department dept = departmentRepository.findByName("Electrical").orElseThrow();
        Category inactiveCat = new Category("ZZZ Inactive-" + UUID.randomUUID(), "Inactive", dept);
        inactiveCat.setActive(false);
        inactiveCat = categoryRepository.saveAndFlush(inactiveCat);
        createdInactiveCategoryId = inactiveCat.getId();

        String pass = "Password123!";
        String stuEmail = uniqueEmail("catstu");
        String admEmail = uniqueEmail("catadm");
        userRepository.saveAndFlush(new User("Stu", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Adm", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        MvcResult res = mockMvc.perform(get("/api/categories").session(stuCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].name").value("Broken Furniture"))
                .andReturn();

        assertThat(res.getResponse().getContentAsString()).doesNotContain("ZZZ Inactive");

        SessionCsrf admCtx = loginUser(admEmail, pass);
        mockMvc.perform(get("/api/categories").session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10));
    }

    @Test
    void shouldCreateComplaintWithJpegAndPngAndIgnoreClientProtectedFields() throws Exception {
        String pass = "Password123!";
        String stuEmail = uniqueEmail("compstu");
        String stfEmail = uniqueEmail("compstf");
        String offEmail = uniqueEmail("compoff");
        String admEmail = uniqueEmail("compadm");
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();

        User student = userRepository.saveAndFlush(new User("Student", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Staff", stfEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Official", offEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Admin", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        Category category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
        Department expectedDept = departmentRepository.findById(category.getDepartment().getId()).orElseThrow();
        MockMultipartFile jpeg = new MockMultipartFile("photo", "fan.jpg", "image/jpeg", createImageBytes("jpg"));
        MockMultipartFile png = new MockMultipartFile("photo", "fan.png", "image/png", createImageBytes("png"));

        // Unauthenticated rejected
        mockMvc.perform(multipart("/api/complaints").file(jpeg))
                .andExpect(status().isForbidden());

        // Official & Admin rejected
        SessionCsrf offCtx = loginUser(offEmail, pass);
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(offCtx.session()).header(offCtx.headerName(), offCtx.token())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isForbidden());

        SessionCsrf admCtx = loginUser(admEmail, pass);
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(admCtx.session()).header(admCtx.headerName(), admCtx.token())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isForbidden());

        // Student creates valid JPEG complaint while attempting to spoof status/priority/reporterId/departmentId
        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session())
                        .header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "  Ceiling fan not working  ")
                        .param("description", "  Fan stopped in Room 302  ")
                        .param("location", "  CSE Block, Room 302  ")
                        .param("categoryId", category.getId().toString())
                        .param("reporterId", "999999")
                        .param("status", "CLOSED")
                        .param("priority", "HIGH")
                        .param("departmentId", electrical.getId().toString()))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.title").value("Ceiling fan not working"))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.voteCount").value(0))
                .andExpect(jsonPath("$.affectedUserCount").value(1))
                .andExpect(jsonPath("$.departmentId").value(expectedDept.getId()))
                .andExpect(jsonPath("$.departmentName").value(expectedDept.getName()))
                .andExpect(jsonPath("$.firstResponseAt").doesNotExist())
                .andExpect(jsonPath("$.reporterId").value(student.getId()))
                .andExpect(jsonPath("$.beforePhotoUrl").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        String body = createRes.getResponse().getContentAsString();
        assertThat(body).doesNotContain("complaints/before/");
        assertThat(body).doesNotContain("passwordHash");

        // Staff creates valid PNG complaint
        SessionCsrf stfCtx = loginUser(stfEmail, pass);
        mockMvc.perform(multipart("/api/complaints").file(png)
                        .session(stfCtx.session())
                        .header(stfCtx.headerName(), stfCtx.token())
                        .param("title", "Projector issue")
                        .param("description", "No display")
                        .param("location", "Lab 1")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldRejectInvalidComplaintCreationInputsAndMissingCsrf() throws Exception {
        String pass = "Password123!";
        String stuEmail = uniqueEmail("badcomp");
        userRepository.saveAndFlush(new User("Student", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        SessionCsrf stuCtx = loginUser(stuEmail, pass);

        Category category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category inactiveCat = new Category("Inactive-" + UUID.randomUUID(), "Desc", electrical);
        inactiveCat.setActive(false);
        inactiveCat = categoryRepository.saveAndFlush(inactiveCat);
        createdInactiveCategoryId = inactiveCat.getId();

        MockMultipartFile jpeg = new MockMultipartFile("photo", "fan.jpg", "image/jpeg", createImageBytes("jpg"));

        // Missing CSRF
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isForbidden());

        // Whitespace-only title
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "   ").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isBadRequest());

        // Nonexistent category -> 404
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", "9999999"))
                .andExpect(status().isNotFound());

        // Inactive category -> 400
        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", inactiveCat.getId().toString()))
                .andExpect(status().isBadRequest());

        // Multiple uploaded photos -> 400
        MockMultipartFile secondPhoto = new MockMultipartFile("photo", "fan2.jpg", "image/jpeg", createImageBytes("jpg"));
        mockMvc.perform(multipart("/api/complaints").file(jpeg).file(secondPhoto)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Test").param("description", "Desc").param("location", "Loc")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRollbackComplaintAndDeleteUploadedPhotoWhenHistorySaveFails() throws Exception {
        String pass = "Password123!";
        String stuEmail = uniqueEmail("rollback");
        userRepository.saveAndFlush(new User("Student", stuEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        SessionCsrf stuCtx = loginUser(stuEmail, pass);
        Category category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
        Department expectedDept = departmentRepository.findById(category.getDepartment().getId()).orElseThrow();
        MockMultipartFile jpeg = new MockMultipartFile("photo", "fan.jpg", "image/jpeg", createImageBytes("jpg"));

        Path beforeDir = tempUploadDir.resolve("complaints").resolve("before");
        long filesBefore = Files.exists(beforeDir) ? Files.list(beforeDir).count() : 0L;

        doThrow(new RuntimeException("Simulated history failure"))
                .when(complaintHistoryRepository).saveAndFlush(any());

        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Rollback Test")
                        .param("description", "Should clean up file")
                        .param("location", "Room 101")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isInternalServerError());

        assertThat(complaintRepository.count()).isZero();
        long filesAfter = Files.exists(beforeDir) ? Files.list(beforeDir).count() : 0L;
        assertThat(filesAfter).isEqualTo(filesBefore);

        // Also simulate failure on the 2nd initial history entry (ASSIGNED) after REPORTED succeeds
        reset(complaintHistoryRepository);
        AtomicInteger callCount = new AtomicInteger(0);
        doAnswer(invocation -> {
            if (callCount.incrementAndGet() == 2) {
                throw new RuntimeException("Simulated ASSIGNED history failure");
            }
            return invocation.callRealMethod();
        }).when(complaintHistoryRepository).saveAndFlush(any());

        mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stuCtx.session()).header(stuCtx.headerName(), stuCtx.token())
                        .param("title", "Rollback Second History")
                        .param("description", "Should roll back complaint, REPORTED history, and photo")
                        .param("location", "Room 101")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isInternalServerError());
        reset(complaintHistoryRepository);

        assertThat(complaintRepository.count()).isZero();
        assertThat(complaintHistoryRepository.count()).isZero();
        long filesAfterSecond = Files.exists(beforeDir) ? Files.list(beforeDir).count() : 0L;
        assertThat(filesAfterSecond).isEqualTo(filesBefore);
    }

    @Test
    void shouldAllowEditingOwnReportedComplaintAndRejectNonEditableOrUnauthorizedEdits() throws Exception {
        String pass = "Password123!";
        String ownerEmail = uniqueEmail("editowner");
        String otherEmail = uniqueEmail("editother");
        String adminEmail = uniqueEmail("editadmin");
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();

        User owner = userRepository.saveAndFlush(new User("Owner", ownerEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Other", otherEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Admin", adminEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        var categories = categoryRepository.findByActiveTrueOrderByNameAsc();
        Category cat1 = categories.get(0);
        Category cat2 = categories.get(1);

        // Newly created complaint is automatically ASSIGNED, so reporter editing returns 409 Conflict
        SessionCsrf ownerCtx = loginUser(ownerEmail, pass);
        MockMultipartFile jpeg = new MockMultipartFile("photo", "fan.jpg", "image/jpeg", createImageBytes("jpg"));
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(ownerCtx.session()).header(ownerCtx.headerName(), ownerCtx.token())
                        .param("title", "Auto Assigned Title")
                        .param("description", "Auto Assigned Desc")
                        .param("location", "Room 100")
                        .param("categoryId", cat1.getId().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andReturn();

        Long assignedId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(put("/api/complaints/" + assignedId)
                        .session(ownerCtx.session()).header(ownerCtx.headerName(), ownerCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Edit Assigned", "description", "Desc", "location", "Loc", "categoryId", cat2.getId()
                        ))))
                .andExpect(status().isConflict());

        // Legacy unassigned REPORTED complaint can still be edited by reporter
        Complaint legacyComplaint = new Complaint(
                "Original Title",
                "Original Desc",
                "Room 100",
                owner,
                cat1,
                null,
                "complaints/before/legacy.jpg"
        );
        legacyComplaint.setStatus(ComplaintStatus.REPORTED);
        legacyComplaint = complaintRepository.saveAndFlush(legacyComplaint);
        Long complaintId = legacyComplaint.getId();
        String originalPhotoPath = legacyComplaint.getBeforePhotoPath();

        // Owner edits legacy reported complaint
        mockMvc.perform(put("/api/complaints/" + complaintId)
                        .session(ownerCtx.session()).header(ownerCtx.headerName(), ownerCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Updated Title",
                                "description", "Updated Desc",
                                "location", "Room 102",
                                "categoryId", cat2.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Title"))
                .andExpect(jsonPath("$.categoryId").value(cat2.getId()))
                .andExpect(jsonPath("$.status").value("REPORTED"));

        Complaint afterEdit = complaintRepository.findById(complaintId).orElseThrow();
        assertThat(afterEdit.getBeforePhotoPath()).isEqualTo(originalPhotoPath);
        assertThat(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId)).isEmpty();

        // Other student gets 404
        SessionCsrf otherCtx = loginUser(otherEmail, pass);
        mockMvc.perform(put("/api/complaints/" + complaintId)
                        .session(otherCtx.session()).header(otherCtx.headerName(), otherCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Hack", "description", "Hack", "location", "Hack", "categoryId", cat2.getId()
                        ))))
                .andExpect(status().isNotFound());

        // Admin gets 403
        SessionCsrf adminCtx = loginUser(adminEmail, pass);
        mockMvc.perform(put("/api/complaints/" + complaintId)
                        .session(adminCtx.session()).header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Admin Edit", "description", "Desc", "location", "Loc", "categoryId", cat2.getId()
                        ))))
                .andExpect(status().isForbidden());

        // Non-REPORTED complaint returns 409 Conflict
        afterEdit.setStatus(ComplaintStatus.ASSIGNED);
        afterEdit.setDepartment(electrical);
        complaintRepository.saveAndFlush(afterEdit);

        mockMvc.perform(put("/api/complaints/" + complaintId)
                        .session(ownerCtx.session()).header(ownerCtx.headerName(), ownerCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Too Late", "description", "Desc", "location", "Loc", "categoryId", cat2.getId()
                        ))))
                .andExpect(status().isConflict());
    }
}
