package com.infraresolve.complaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintAuthorizationIntegrationTest {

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
    private ComplaintHistoryRepository complaintHistoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanUp() {
        complaintHistoryRepository.deleteAll();
        complaintRepository.deleteAll();
        userRepository.deleteAll();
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
            g.setColor(Color.RED);
            g.fillRect(0, 0, 16, 16);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        return baos.toByteArray();
    }

    @Test
    void shouldEnforceAccessControlForDetailsPhotoHistoryMyListAndAdminList() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department maintenance = departmentRepository.findByName("Maintenance").orElseThrow();
        Category category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);

        String stu1Email = uniqueEmail("stu1");
        String stu2Email = uniqueEmail("stu2");
        String elecOffEmail = uniqueEmail("elecoff");
        String maintOffEmail = uniqueEmail("maintoff");
        String admEmail = uniqueEmail("adm");

        User stu1 = userRepository.saveAndFlush(new User("Student 1", stu1Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Student 2", stu2Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Elec Official", elecOffEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Maint Official", maintOffEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, maintenance));
        userRepository.saveAndFlush(new User("Admin", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        SessionCsrf stu1Ctx = loginUser(stu1Email, pass);
        SessionCsrf stu2Ctx = loginUser(stu2Email, pass);
        SessionCsrf elecCtx = loginUser(elecOffEmail, pass);
        SessionCsrf maintCtx = loginUser(maintOffEmail, pass);
        SessionCsrf admCtx = loginUser(admEmail, pass);

        // Empty admin list initially
        mockMvc.perform(get("/api/admin/complaints").session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Student 1 creates complaint (Broken Furniture -> automatically assigned to Maintenance)
        MockMultipartFile jpeg = new MockMultipartFile("photo", "leak.jpg", "image/jpeg", createImageBytes());
        MvcResult createRes = mockMvc.perform(multipart("/api/complaints").file(jpeg)
                        .session(stu1Ctx.session()).header(stu1Ctx.headerName(), stu1Ctx.token())
                        .param("title", "Broken desk")
                        .param("description", "Desk leg broken in Lab 3")
                        .param("location", "Lab 3")
                        .param("categoryId", category.getId().toString()))
                .andExpect(status().isCreated())
                .andReturn();

        Long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // /my listing
        mockMvc.perform(get("/api/complaints/my").session(stu1Ctx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/complaints/my?status=ASSIGNED").session(stu1Ctx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/complaints/my?status=INVALID").session(stu1Ctx.session()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/complaints/my").session(stu2Ctx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/complaints/" + complaintId)).andExpect(status().isUnauthorized());

        // Student 2 gets 404 for details, photo, history
        mockMvc.perform(get("/api/complaints/" + complaintId).session(stu2Ctx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(stu2Ctx.session())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/history").session(stu2Ctx.session())).andExpect(status().isNotFound());

        // Unassigned legacy complaint -> official gets 404
        Complaint legacyUnassigned = new Complaint("Legacy", "Desc", "Loc", stu1, category, null, "complaints/before/legacy.jpg");
        legacyUnassigned = complaintRepository.saveAndFlush(legacyUnassigned);
        mockMvc.perform(get("/api/complaints/" + legacyUnassigned.getId()).session(elecCtx.session())).andExpect(status().isNotFound());

        // Reporter & Admin can view details, photo, history
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(stu1Ctx.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "no-store, private"));

        mockMvc.perform(get("/api/complaints/" + complaintId + "/history").session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].action").value("REPORTED"))
                .andExpect(jsonPath("$[0].oldStatus").doesNotExist())
                .andExpect(jsonPath("$[0].newStatus").value("REPORTED"))
                .andExpect(jsonPath("$[1].action").value("ASSIGNED"))
                .andExpect(jsonPath("$[1].actorId").doesNotExist())
                .andExpect(jsonPath("$[1].newStatus").value("ASSIGNED"));

        // Assigned official (Maintenance) can view; Electrical official gets 404
        mockMvc.perform(get("/api/complaints/" + complaintId).session(maintCtx.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(maintCtx.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/complaints/" + complaintId + "/history").session(maintCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/complaints/" + complaintId).session(elecCtx.session()))
                .andExpect(status().isNotFound());

        Complaint complaint = complaintRepository.findById(complaintId).orElseThrow();

        // Public /uploads/** is not exposed
        mockMvc.perform(get("/uploads/" + complaint.getBeforePhotoPath()))
                .andExpect(status().isUnauthorized());

        // Admin complaint listing & filters (includes both auto-assigned and legacy unassigned)
        mockMvc.perform(get("/api/admin/complaints").session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/admin/complaints?status=ASSIGNED&categoryId=" + category.getId()).session(admCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/admin/complaints?status=INVALID").session(admCtx.session()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/complaints").session(stu1Ctx.session()))
                .andExpect(status().isForbidden());

        // Missing physical photo file returns 404 safely
        Path stored = tempUploadDir.resolve(complaint.getBeforePhotoPath());
        assertThat(Files.exists(stored)).isTrue();
        Files.deleteIfExists(stored);
        mockMvc.perform(get("/api/complaints/" + complaintId + "/photo").session(stu1Ctx.session()))
                .andExpect(status().isNotFound());
    }
}
