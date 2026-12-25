package com.infraresolve.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.repository.UserRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpTestUsers() {
        userRepository.deleteAll();
    }

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private record CsrfHolder(String token, String headerName, MockHttpSession session) {}

    private CsrfHolder fetchCsrf(MockHttpSession existingSession) throws Exception {
        var requestBuilder = get("/api/auth/csrf");
        if (existingSession != null) {
            requestBuilder.session(existingSession);
        }
        MvcResult result = mockMvc.perform(requestBuilder)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        return new CsrfHolder(json.get("token").asText(), json.get("headerName").asText(), session);
    }

    @Test
    void testDatabaseMustBeInfraresolveTest() {
        String dbName = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertThat(dbName).isEqualTo("infraresolve_test");
    }

    @Test
    void shouldRegisterStudentAndStaffWithLowercaseEmailAndBcryptHash() throws Exception {
        CsrfHolder csrf = fetchCsrf(null);
        String rawPassword = "Password123!";
        String studentEmail = "  Student." + UUID.randomUUID().toString().substring(0, 8) + "@Example.COM ";

        MvcResult studentRes = mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "  Test Student  ",
                                "email", studentEmail,
                                "password", rawPassword,
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Test Student"))
                .andExpect(jsonPath("$.email").value(studentEmail.trim().toLowerCase()))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        assertThat(studentRes.getResponse().getContentAsString()).doesNotContain("password");

        User savedStudent = userRepository.findByEmail(studentEmail.trim().toLowerCase()).orElseThrow();
        assertThat(savedStudent.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(savedStudent.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches(rawPassword, savedStudent.getPasswordHash())).isTrue();

        String staffEmail = uniqueEmail("staff");
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Test Staff",
                                "email", staffEmail,
                                "password", rawPassword,
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STAFF"));
    }

    @Test
    void shouldRejectDuplicateAndCaseInsensitiveDuplicateEmailOnRegister() throws Exception {
        CsrfHolder csrf = fetchCsrf(null);
        String email = uniqueEmail("dup");

        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "First User",
                                "email", email,
                                "password", "Password123!",
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Second User",
                                "email", email.toUpperCase(),
                                "password", "Password123!",
                                "role", "STAFF"
                        ))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectInvalidRegistrationInputsAndPrivilegedRoles() throws Exception {
        CsrfHolder csrf = fetchCsrf(null);

        // Invalid email
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User",
                                "email", "not-an-email",
                                "password", "Password123!",
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Missing name
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "   ",
                                "email", uniqueEmail("noname"),
                                "password", "Password123!",
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Missing password
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User",
                                "email", uniqueEmail("nopass"),
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Short password
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User",
                                "email", uniqueEmail("short"),
                                "password", "short",
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Password exceeding 72 UTF-8 bytes (ASCII)
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User",
                                "email", uniqueEmail("long"),
                                "password", "a".repeat(73),
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Multibyte UTF-8 password exceeding 72 bytes (37 chars = 74 bytes)
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User",
                                "email", uniqueEmail("utf8long"),
                                "password", "é".repeat(37),
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Public ADMIN registration rejected
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Admin Try",
                                "email", uniqueEmail("admintry"),
                                "password", "Password123!",
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isBadRequest());

        // Public DEPARTMENT_OFFICIAL registration rejected
        mockMvc.perform(post("/api/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Official Try",
                                "email", uniqueEmail("offtry"),
                                "password", "Password123!",
                                "role", "DEPARTMENT_OFFICIAL"
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRegisterLoginAndLogoutWithoutValidCsrfToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "No Csrf",
                                "email", uniqueEmail("nocsrf"),
                                "password", "Password123!",
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", uniqueEmail("nocsrflogin"),
                                "password", "Password123!"
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldCompleteLoginSessionRotationMeAndLogoutFlow() throws Exception {
        String email = uniqueEmail("flow");
        String rawPassword = "Password123!";
        CsrfHolder csrfBeforeLogin = fetchCsrf(null);

        mockMvc.perform(post("/api/auth/register")
                        .session(csrfBeforeLogin.session())
                        .header(csrfBeforeLogin.headerName(), csrfBeforeLogin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Flow Student",
                                "email", email,
                                "password", rawPassword,
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isCreated());

        // Unauthenticated /api/auth/me returns 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        String sessionIdBeforeLogin = csrfBeforeLogin.session().getId();

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .session(csrfBeforeLogin.session())
                        .header(csrfBeforeLogin.headerName(), csrfBeforeLogin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", rawPassword
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        assertThat(loginRes.getResponse().getContentAsString()).doesNotContain("password");

        MockHttpSession authenticatedSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertThat(authenticatedSession).isNotNull();
        assertThat(authenticatedSession.getId()).isNotEqualTo(sessionIdBeforeLogin);

        // Authenticated /api/auth/me succeeds
        mockMvc.perform(get("/api/auth/me").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Old pre-login CSRF token must be rejected after login rotation
        mockMvc.perform(post("/api/auth/logout")
                        .session(authenticatedSession)
                        .header(csrfBeforeLogin.headerName(), csrfBeforeLogin.token()))
                .andExpect(status().isForbidden());

        // Fresh CSRF token works after login for logout
        CsrfHolder csrfAfterLogin = fetchCsrf(authenticatedSession);
        mockMvc.perform(post("/api/auth/logout")
                        .session(authenticatedSession)
                        .header(csrfAfterLogin.headerName(), csrfAfterLogin.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));

        // Session invalidated; /api/auth/me returns 401
        assertThat(authenticatedSession.isInvalid()).isTrue();
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnGenericUnauthorizedForWrongPasswordUnknownEmailAndInactiveAccount() throws Exception {
        String activeEmail = uniqueEmail("active");
        String inactiveEmail = uniqueEmail("inactive");
        String rawPassword = "Password123!";

        userRepository.saveAndFlush(new User(
                "Active User",
                activeEmail,
                passwordEncoder.encode(rawPassword),
                Role.STUDENT,
                null
        ));

        User inactiveUser = new User(
                "Inactive User",
                inactiveEmail,
                passwordEncoder.encode(rawPassword),
                Role.STAFF,
                null
        );
        inactiveUser.setActive(false);
        userRepository.saveAndFlush(inactiveUser);

        CsrfHolder csrf = fetchCsrf(null);

        // Wrong password
        mockMvc.perform(post("/api/auth/login")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", activeEmail,
                                "password", "WrongPassword!"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // Unknown email
        mockMvc.perform(post("/api/auth/login")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", uniqueEmail("unknown"),
                                "password", rawPassword
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // Inactive account
        mockMvc.perform(post("/api/auth/login")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", inactiveEmail,
                                "password", rawPassword
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }
}
