package com.autocare.branch;

import com.autocare.branch.dto.SwitchBranchRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BranchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private Branch branchA;
    private Branch branchB;
    private Branch inactiveBranch;
    private User staffUser;
    private User adminUser;

    @BeforeEach
    void setUp() {
        branchA = branchRepository.findByBranchCode("BR-A").orElseGet(() ->
                branchRepository.save(new Branch("BR-A", "Branch Alpha", "Colombo", "111", "alpha@autocare.local", true, true)));

        branchB = branchRepository.findByBranchCode("BR-B").orElseGet(() ->
                branchRepository.save(new Branch("BR-B", "Branch Beta", "Galle", "222", "beta@autocare.local", false, true)));

        inactiveBranch = branchRepository.findByBranchCode("BR-INACTIVE").orElseGet(() ->
                branchRepository.save(new Branch("BR-INACTIVE", "Inactive Branch", "Jaffna", "333", "inactive@autocare.local", false, false)));

        // Staff only assigned to branchA
        staffUser = userRepository.findByEmail("branch_staff@autocare.local").orElseGet(() -> {
            User u = new User("Branch Staff", "branch_staff@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branchA);
            return userRepository.save(u);
        });

        adminUser = userRepository.findByEmail("branch_admin@autocare.local").orElseGet(() -> {
            User u = new User("Branch Admin", "branch_admin@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("Staff can only retrieve assigned active branches")
    @WithUserDetails(value = "branch_staff@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_canOnlyGetAssignedBranches() throws Exception {
        mockMvc.perform(get("/api/v1/branches/accessible"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[?(@.branchCode == 'BR-A')]").exists())
                .andExpect(jsonPath("$.data[?(@.branchCode == 'BR-B')]").doesNotExist());
    }

    @Test
    @DisplayName("Admin can retrieve all active branches")
    @WithUserDetails(value = "branch_admin@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canGetBothActiveBranches() throws Exception {
        mockMvc.perform(get("/api/v1/branches/accessible"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.branchCode == 'BR-A')]").exists())
                .andExpect(jsonPath("$.data[?(@.branchCode == 'BR-B')]").exists())
                .andExpect(jsonPath("$.data[?(@.branchCode == 'BR-INACTIVE')]").doesNotExist());
    }

    @Test
    @DisplayName("Staff switching to unassigned branch is rejected with 403 Forbidden")
    @WithUserDetails(value = "branch_staff@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_switchingToUnauthorizedBranch_shouldBeRejected() throws Exception {
        SwitchBranchRequest request = new SwitchBranchRequest(branchB.getId());

        mockMvc.perform(post("/api/v1/branches/switch")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Unauthorized access to this branch."));
    }

    @Test
    @DisplayName("Admin can switch to any active branch")
    @WithUserDetails(value = "branch_admin@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_switchingToAnyActiveBranch_shouldSucceed() throws Exception {
        SwitchBranchRequest request = new SwitchBranchRequest(branchB.getId());

        mockMvc.perform(post("/api/v1/branches/switch")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branchCode").value("BR-B"));
    }
}
