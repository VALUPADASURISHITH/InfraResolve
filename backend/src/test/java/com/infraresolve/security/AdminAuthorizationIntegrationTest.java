package com.infraresolve.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infraresolve.entity.Department;
import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.repository.DepartmentRepository;
import com.infraresolve.repository.UserRepository;
import com.infraresolve.service.AdminUserService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminUserService adminUserService;

    private Long createdInactiveDeptId;

    @AfterEach
    void cleanUp() {
        userRepository.deleteAll();
        if (createdInactiveDeptId != null) {
            departmentRepository.deleteById(createdInactiveDeptId);
            createdInactiveDeptId = null;
        }
    }

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private record SessionCsrf(MockHttpSession session, String token, String headerName) {}

    private SessionCsrf loginAs(String email, String rawPassword) throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfRes.getResponse().getContentAsString());
        MockHttpSession session = (MockHttpSession) csrfRes.getRequest().getSession(false);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header(csrfJson.get("headerName").asText(), csrfJson.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", rawPassword
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) loginRes.getRequest().getSession(false);

        MvcResult nextCsrfRes = mockMvc.perform(get("/api/auth/csrf").session(authSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode nextCsrf = objectMapper.readTree(nextCsrfRes.getResponse().getContentAsString());

        return new SessionCsrf(
                authSession,
                nextCsrf.get("token").asText(),
                nextCsrf.get("headerName").asText()
        );
    }

    @Test
    void shouldEnforceRoleBasedAccessOnAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());

        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        String pass = "Password123!";

        String studentEmail = uniqueEmail("stu");
        String staffEmail = uniqueEmail("stf");
        String officialEmail = uniqueEmail("off");
        String adminEmail = uniqueEmail("adm");

        userRepository.saveAndFlush(new User("Student", studentEmail, passwordEncoder.encode(pass), Role.STUDENT, null));
        userRepository.saveAndFlush(new User("Staff", staffEmail, passwordEncoder.encode(pass), Role.STAFF, null));
        userRepository.saveAndFlush(new User("Official", officialEmail, passwordEncoder.encode(pass), Role.DEPARTMENT_OFFICIAL, electrical));
        userRepository.saveAndFlush(new User("Admin", adminEmail, passwordEncoder.encode(pass), Role.ADMIN, null));

        mockMvc.perform(get("/api/admin/users").session(loginAs(studentEmail, pass).session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users").session(loginAs(staffEmail, pass).session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users").session(loginAs(officialEmail, pass).session()))
                .andExpect(status().isForbidden());

        MvcResult adminRes = mockMvc.perform(get("/api/admin/users").session(loginAs(adminEmail, pass).session()))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(adminRes.getResponse().getContentAsString()).doesNotContain("passwordHash");
    }

    @Test
    void shouldCreateUsersAndValidateRoleDepartmentRulesAndDepartmentsLookup() throws Exception {
        String pass = "Password123!";
        String adminEmail = uniqueEmail("admincreate");
        userRepository.saveAndFlush(new User("Admin", adminEmail, passwordEncoder.encode(pass), Role.ADMIN, null));
        SessionCsrf adminCtx = loginAs(adminEmail, pass);

        Department electrical = departmentRepository.findByName("Electrical").orElseThrow();
        Department inactiveDept = new Department("Inactive-" + UUID.randomUUID().toString().substring(0, 6), "Inactive");
        inactiveDept.setActive(false);
        inactiveDept = departmentRepository.saveAndFlush(inactiveDept);
        createdInactiveDeptId = inactiveDept.getId();

        // Missing CSRF token rejected
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "No Csrf",
                                "email", uniqueEmail("nocsrf"),
                                "password", pass,
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isForbidden());

        // Create student, staff, official, admin
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Created Student",
                                "email", uniqueEmail("cstu"),
                                "password", pass,
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Created Staff",
                                "email", uniqueEmail("cstf"),
                                "password", pass,
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STAFF"));

        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Created Official",
                                "email", uniqueEmail("coff"),
                                "password", pass,
                                "role", "DEPARTMENT_OFFICIAL",
                                "departmentId", electrical.getId()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DEPARTMENT_OFFICIAL"))
                .andExpect(jsonPath("$.departmentName").value("Electrical"));

        String secondAdminEmail = uniqueEmail("cadm");
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Second Admin",
                                "email", secondAdminEmail,
                                "password", pass,
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // Duplicate email rejected
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Dup Admin",
                                "email", secondAdminEmail,
                                "password", pass,
                                "role", "STUDENT"
                        ))))
                .andExpect(status().isConflict());

        // Official without department rejected (400)
        Map<String, Object> officialNoDept = new HashMap<>();
        officialNoDept.put("name", "No Dept");
        officialNoDept.put("email", uniqueEmail("nodept"));
        officialNoDept.put("password", pass);
        officialNoDept.put("role", "DEPARTMENT_OFFICIAL");
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(officialNoDept)))
                .andExpect(status().isBadRequest());

        // Nonexistent department rejected (404)
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Missing Dept",
                                "email", uniqueEmail("missingdept"),
                                "password", pass,
                                "role", "DEPARTMENT_OFFICIAL",
                                "departmentId", 9999999L
                        ))))
                .andExpect(status().isNotFound());

        // Inactive department rejected (400)
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Inactive Dept",
                                "email", uniqueEmail("inactivedept"),
                                "password", pass,
                                "role", "DEPARTMENT_OFFICIAL",
                                "departmentId", inactiveDept.getId()
                        ))))
                .andExpect(status().isBadRequest());

        // Invalid role-department combination (STUDENT with departmentId -> 400)
        mockMvc.perform(post("/api/admin/users")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Student With Dept",
                                "email", uniqueEmail("stuwithdept"),
                                "password", pass,
                                "role", "STUDENT",
                                "departmentId", electrical.getId()
                        ))))
                .andExpect(status().isBadRequest());

        // Admin department lookup returns only active departments
        mockMvc.perform(get("/api/admin/departments").session(adminCtx.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void shouldDeactivateReactivateProtectSelfAndLastAdminAndInvalidateActiveSession() throws Exception {
        String pass = "Password123!";
        String adminEmail = uniqueEmail("solo_admin");
        String targetEmail = uniqueEmail("target_user");

        User admin = userRepository.saveAndFlush(
                new User("Solo Admin", adminEmail, passwordEncoder.encode(pass), Role.ADMIN, null)
        );
        User target = userRepository.saveAndFlush(
                new User("Target Student", targetEmail, passwordEncoder.encode(pass), Role.STUDENT, null)
        );

        SessionCsrf targetCtx = loginAs(targetEmail, pass);
        mockMvc.perform(get("/api/auth/me").session(targetCtx.session()))
                .andExpect(status().isOk());

        SessionCsrf adminCtx = loginAs(adminEmail, pass);

        // Admin cannot deactivate own account
        mockMvc.perform(put("/api/admin/users/" + admin.getId() + "/active")
                        .session(adminCtx.session())
                        .header(adminCtx.headerName(), adminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isBadRequest());

        // Last active admin cannot be deactivated even by another admin (simulate second admin)
        String secondAdminEmail = uniqueEmail("second_admin");
        User secondAdmin = userRepository.saveAndFlush(
                new User("Second Admin", secondAdminEmail, passwordEncoder.encode(pass), Role.ADMIN, null)
        );
        // Deactivate first admin (allowed because 2 admins exist)
        SessionCsrf secondAdminCtx = loginAs(secondAdminEmail, pass);
        mockMvc.perform(put("/api/admin/users/" + admin.getId() + "/active")
                        .session(secondAdminCtx.session())
                        .header(secondAdminCtx.headerName(), secondAdminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Reactivate first admin for remaining tests
        mockMvc.perform(put("/api/admin/users/" + admin.getId() + "/active")
                        .session(secondAdminCtx.session())
                        .header(secondAdminCtx.headerName(), secondAdminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        // Deactivate target user
        mockMvc.perform(put("/api/admin/users/" + target.getId() + "/active")
                        .session(secondAdminCtx.session())
                        .header(secondAdminCtx.headerName(), secondAdminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Previously authenticated target user immediately loses access
        mockMvc.perform(get("/api/auth/me").session(targetCtx.session()))
                .andExpect(status().isUnauthorized());

        // Deactivated user cannot log in
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf")).andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfRes.getResponse().getContentAsString());
        mockMvc.perform(post("/api/auth/login")
                        .session((MockHttpSession) csrfRes.getRequest().getSession(false))
                        .header(csrfJson.get("headerName").asText(), csrfJson.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", targetEmail,
                                "password", pass
                        ))))
                .andExpect(status().isUnauthorized());

        // Reactivate target user -> can log in again
        mockMvc.perform(put("/api/admin/users/" + target.getId() + "/active")
                        .session(secondAdminCtx.session())
                        .header(secondAdminCtx.headerName(), secondAdminCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        SessionCsrf reactivatedCtx = loginAs(targetEmail, pass);
        mockMvc.perform(get("/api/auth/me").session(reactivatedCtx.session()))
                .andExpect(status().isOk());

        // Delete secondAdmin and verify last active admin cannot be deactivated
        userRepository.deleteById(secondAdmin.getId());
        assertThatThrownBy(() -> adminUserService.updateUserActive(admin.getId(), false, "other.admin@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("last active administrator");
    }
}
