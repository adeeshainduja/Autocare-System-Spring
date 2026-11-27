package com.autocare.security;

import com.autocare.common.exception.GlobalExceptionHandler;
import com.autocare.health.controller.HealthController;
import com.autocare.health.service.HealthService;
import com.autocare.security.authorization.EnsureActiveUserFilter;
import com.autocare.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class)
@Import({
        SecurityConfig.class,
        HealthService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        EnsureActiveUserFilter.class
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserRepository userRepository;

    @Test
    @DisplayName("Protected endpoint should reject unauthenticated access with HTTP 401 JSON")
    void protectedEndpoint_shouldReturnUnauthorizedForAnonymousUsers() throws Exception {
        mockMvc.perform(get("/api/v1/protected-resource")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Full authentication is required to access this resource."))
                .andExpect(jsonPath("$.path").value("/api/v1/protected-resource"));
    }

    @Test
    @DisplayName("Unauthenticated POST request without CSRF should be denied")
    void postWithoutCsrf_shouldBeRejected() throws Exception {
        mockMvc.perform(post("/api/v1/protected-resource")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"value\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Public health endpoint should be accessible without authentication or CSRF")
    void healthEndpoint_shouldBypassCsrfAndAuth() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
