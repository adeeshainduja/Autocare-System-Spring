package com.autocare.user;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.user.dto.CreateUserRequest;
import com.autocare.user.dto.UpdateUserRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminUserControllerTest {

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

    private User adminUser;
    private User staffUser;
    private Branch activeBranch;

    @BeforeEach
    void setUp() {
        activeBranch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(new Branch("BR-ADM-TEST", "Admin Test Branch", "Kandy", "111", "adm@test.local", true, true)));

        adminUser = userRepository.findByEmail("admin_mgmt@autocare.local").orElseGet(() -> {
            User u = new User("Management Admin", "admin_mgmt@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(activeBranch);
            return userRepository.save(u);
        });

        staffUser = userRepository.findByEmail("staff_mgmt@autocare.local").orElseGet(() -> {
            User u = new User("Management Staff", "staff_mgmt@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(activeBranch);
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("Staff user cannot access admin user list - HTTP 403 Forbidden")
    @WithUserDetails(value = "staff_mgmt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_cannotAccessUserManagement() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin user can access user list with pagination - HTTP 200 OK")
    @WithUserDetails(value = "admin_mgmt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canAccessUserManagementList() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("Admin can create a new staff account with branch assignment")
    @WithUserDetails(value = "admin_mgmt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canCreateStaffAccount() throws Exception {
        String uniqueEmail = "tech_" + System.currentTimeMillis() + "@autocare.local";
        CreateUserRequest request = new CreateUserRequest(
                "New Technician",
                uniqueEmail,
                "+94 77 123 4567",
                UserRole.STAFF,
                UserStatus.ACTIVE,
                activeBranch.getId(),
                "SecurePassword123!"
        );

        mockMvc.perform(post("/api/v1/admin/users")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value(uniqueEmail))
                .andExpect(jsonPath("$.data.role").value("staff"));
    }

    @Test
    @DisplayName("Admin cannot deactivate their own account")
    @WithUserDetails(value = "admin_mgmt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_cannotDeactivateOwnAccount() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/users/" + adminUser.getId() + "/toggle-status")
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You cannot deactivate your own logged-in account."));
    }

    @Test
    @DisplayName("Admin cannot remove their own admin privileges")
    @WithUserDetails(value = "admin_mgmt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_cannotDemoteOwnAccount() throws Exception {
        UpdateUserRequest request = new UpdateUserRequest(
                "Management Admin",
                adminUser.getEmail(),
                adminUser.getPhone(),
                UserRole.STAFF, // Demotion attempt
                UserStatus.ACTIVE,
                activeBranch.getId(),
                null
        );

        mockMvc.perform(put("/api/v1/admin/users/" + adminUser.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You cannot remove your own administrator privileges."));
    }
}
