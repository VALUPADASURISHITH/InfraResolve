package com.infraresolve.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityRegressionIntegrationTest {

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

    private SessionCsrf fetchAnonymousCsrf() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        return new SessionCsrf(session, json.get("token").asText(), json.get("headerName").asText());
    }

    private SessionCsrf loginUser(String email, String password) throws Exception {
        SessionCsrf anon = fetchAnonymousCsrf();
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .session(anon.session())
                        .header(anon.headerName(), anon.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        MvcResult nextCsrfRes = mockMvc.perform(get("/api/auth/csrf").session(authSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode nextCsrf = objectMapper.readTree(nextCsrfRes.getResponse().getContentAsString());
        return new SessionCsrf(authSession, nextCsrf.get("token").asText(), nextCsrf.get("headerName").asText());
    }

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private String createStoredPhoto(String subdir, String filename) throws Exception {
        Path dir = tempUploadDir.resolve(subdir);
        Files.createDirectories(dir);
        BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.BLUE);
            g.fillRect(0, 0, 12, 12);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        Files.write(dir.resolve(filename), baos.toByteArray());
        return subdir + "/" + filename;
    }

    @Test
    void registrationIgnoresUnexpectedServerControlledProperties() throws Exception {
        SessionCsrf csrf = fetchAnonymousCsrf();
        String email = uniqueEmail("massassign");
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();

        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Normal Student",
                                "email", email,
                                "password", "Password123!",
                                "role", "STUDENT",
                                "active", false,
                                "departmentId", electrical.getId(),
                                "passwordHash", "tampered-hash"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.departmentId").doesNotExist());

        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.STUDENT);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getDepartment()).isNull();
        assertThat(passwordEncoder.matches("Password123!", saved.getPasswordHash())).isTrue();
    }

    @Test
    void crossSessionAndPostLogoutCsrfTokensAreRejected() throws Exception {
        String pass = "Password123!";
        String emailA = uniqueEmail("csrfa");
        String emailB = uniqueEmail("csrfb");
        userRepository.saveAndFlush(new User("User A", emailA, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("User B", emailB, passwordEncoder.encode(pass), Role.STUDENT, null));

        SessionCsrf sessionA = loginUser(emailA, pass);
        SessionCsrf sessionB = loginUser(emailB, pass);

        // Session A using Session B's CSRF token must be rejected
        mockMvc.perform(post("/api/auth/logout")
                        .session(sessionA.session())
                        .header(sessionB.headerName(), sessionB.token()))
                .andExpect(status().isForbidden());

        // Valid logout for Session A invalidates session and token
        mockMvc.perform(post("/api/auth/logout")
                        .session(sessionA.session())
                        .header(sessionA.headerName(), sessionA.token()))
                .andExpect(status().isOk());

        // Reusing Session A's old CSRF token on a fresh anonymous session must be rejected
        SessionCsrf freshAnon = fetchAnonymousCsrf();
        mockMvc.perform(post("/api/auth/login")
                        .session(freshAnon.session())
                        .header(sessionA.headerName(), sessionA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", emailA, "password", pass))))
                .andExpect(status().isForbidden());
    }

    @Test
    void crossComplaintHistoryPhotoIdorAndRoleLifecycleRestrictionsAreEnforced() throws Exception {
        String pass = "Password123!";
        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Category category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);

        String stu1Email = uniqueEmail("idor1");
        String stu2Email = uniqueEmail("idor2");
        String offEmail = uniqueEmail("idoroff");
        String admEmail = uniqueEmail("idoradm");

        User stu1 = userRepository.saveAndFlush(new User("Student 1", stu1Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        User stu2 = userRepository.saveAndFlush(new User("Student 2", stu2Email, passwordEncoder.encode(pass), Role.STUDENT, null));
        User official = userRepository.saveAndFlush(new User("Official", offEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Admin", admEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        String beforeA = createStoredPhoto("complaints/before", "a-before.jpg");
        String beforeB = createStoredPhoto("complaints/before", "b-before.jpg");
        String afterB = createStoredPhoto("complaints/after", "b-after.jpg");

        Complaint complaintA = complaintRepository.saveAndFlush(
                new Complaint("Complaint A", "Desc A", "Loc A", stu1, category, electrical, beforeA)
        );
        Complaint complaintB = new Complaint("Complaint B", "Desc B", "Loc B", stu2, category, electrical, beforeB);
        complaintB.setStatus(ComplaintStatus.RESOLVED);
        complaintB.setAfterPhotoPath(afterB);
        complaintB.setResolutionNote("Fixed B");
        complaintB.setResolvedAt(Instant.now());
        complaintB = complaintRepository.saveAndFlush(complaintB);

        ComplaintHistory histB = new ComplaintHistory(
                complaintB,
                official,
                ComplaintAction.RESOLVED,
                ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.RESOLVED,
                "Fixed B"
        );
        histB.setEvidencePhotoPath(afterB);
        histB = complaintHistoryRepository.saveAndFlush(histB);

        SessionCsrf stu1Ctx = loginUser(stu1Email, pass);
        SessionCsrf offCtx = loginUser(offEmail, pass);
        SessionCsrf admCtx = loginUser(admEmail, pass);

        // Authorized complaint A ID combined with complaint B history ID must return 404
        mockMvc.perform(get("/api/complaints/" + complaintA.getId() + "/history/" + histB.getId() + "/photo")
                        .session(stu1Ctx.session()))
                .andExpect(status().isNotFound());

        // Official and Admin cannot confirm or reopen on behalf of reporter
        String confirmPayload = objectMapper.writeValueAsString(Map.of(
                "expectedResolvedAt", complaintB.getResolvedAt().toString()
        ));
        mockMvc.perform(put("/api/complaints/" + complaintB.getId() + "/confirm")
                        .session(offCtx.session())
                        .header(offCtx.headerName(), offCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/complaints/" + complaintB.getId() + "/confirm")
                        .session(admCtx.session())
                        .header(admCtx.headerName(), admCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmPayload))
                .andExpect(status().isForbidden());

        // Admin cannot acknowledge department complaints
        mockMvc.perform(put("/api/department/complaints/" + complaintA.getId() + "/acknowledge")
                        .session(admCtx.session())
                        .header(admCtx.headerName(), admCtx.token()))
                .andExpect(status().isForbidden());

        // Invalid numeric ID returns 400 without exposing internals; SQLi-like discovery query is parameterized
        mockMvc.perform(get("/api/complaints/not-a-number").session(stu1Ctx.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid parameter value"));

        mockMvc.perform(get("/api/complaints/discover")
                        .param("keyword", "' OR '1'='1")
                        .session(stu1Ctx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
