package com.autocare.auth;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User testAdmin;
    private User testStaff;
    private User testInactiveUser;
    private Branch testBranch;

    @BeforeEach
    void setUp() {
        testBranch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(new Branch("BR-TEST", "Test Branch", "Colombo", "123", "test@test.local", true, true)));

        testAdmin = userRepository.findByEmail("admin_test@autocare.local").orElseGet(() -> {
            User u = new User("Test Admin", "admin_test@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(testBranch);
            return userRepository.save(u);
        });

        testStaff = userRepository.findByEmail("staff_test@autocare.local").orElseGet(() -> {
            User u = new User("Test Staff", "staff_test@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(testBranch);
            return userRepository.save(u);
        });

        testInactiveUser = userRepository.findByEmail("inactive_test@autocare.local").orElseGet(() -> {
            User u = new User("Inactive Staff", "inactive_test@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.INACTIVE);
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("GET /api/v1/auth/csrf returns token details")
    void csrfEndpoint_shouldReturnCsrfToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.headerName").isNotEmpty());
    }

    @Test
    @DisplayName("Valid login should authenticate, establish session, and return user data")
    void login_withValidCredentials_shouldSucceedAndEstablishSession() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "admin_test@autocare.local",
                "password", "Password123!"
        );

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.email").value("admin_test@autocare.local"))
                .andExpect(jsonPath("$.data.user.role").value("admin"))
                .andExpect(jsonPath("$.data.activeBranch.branchCode").isNotEmpty())
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

        // Verify session persists across subsequent requests to /me
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value("admin_test@autocare.local"));
    }

    @Test
    @DisplayName("Login with invalid password should fail with 401")
    void login_withInvalidPassword_shouldReturnUnauthorized() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "admin_test@autocare.local",
                "password", "WrongPassword"
        );

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("The provided credentials do not match our records."));
    }

    @Test
    @DisplayName("Login with deactivated account should fail with 403")
    void login_withInactiveAccount_shouldReturnForbidden() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "inactive_test@autocare.local",
                "password", "Password123!"
        );

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Your account is deactivated. Please contact your administrator."));
    }

    @Test
    @DisplayName("Logout should invalidate session and prevent access to protected endpoints")
    void logout_shouldInvalidateSession() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "staff_test@autocare.local",
                "password", "Password123!"
        );

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        // Perform logout
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(csrf())
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("You have been securely signed out."));

        // Subsequent access with invalidated session should fail with 401
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Repeated failed logins should trigger rate limiting with HTTP 429")
    void loginRateLimiter_shouldBlockAfterFiveFailedAttempts() throws Exception {
        Map<String, String> payload = Map.of(
                "email", "ratelimit_target@autocare.local",
                "password", "WrongPassword"
        );

        // First 5 attempts should return 401
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)))
                    .andExpect(status().isUnauthorized());
        }

        // 6th attempt should be blocked with 429 Too Many Requests
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }
}
