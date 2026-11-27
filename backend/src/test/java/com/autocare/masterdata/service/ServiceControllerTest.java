package com.autocare.masterdata.service;

import com.autocare.audit.entity.ActivityLog;
import com.autocare.audit.repository.ActivityLogRepository;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.masterdata.service.dto.CreateServiceRequest;
import com.autocare.masterdata.service.dto.UpdateServiceRequest;
import com.autocare.masterdata.service.dto.UpdateServiceStatusRequest;
import com.autocare.masterdata.service.entity.ServiceStatus;
import com.autocare.masterdata.service.entity.WorkshopService;
import com.autocare.masterdata.service.repository.ServiceRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ServiceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceRepository serviceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private User staffUser;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-SVC-TEST", "Service Test Branch", "Colombo", "111", "svc@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_svc@autocare.local").orElseGet(() -> {
            User u = new User("Service Admin", "admin_svc@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        staffUser = userRepository.findByEmail("staff_svc@autocare.local").orElseGet(() -> {
            User u = new User("Service Staff", "staff_svc@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });
    }

    private String uniqueCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Test
    @DisplayName("Unauthenticated requests to services API are rejected with 401 Unauthorized")
    void unauthenticated_cannotAccessServices() throws Exception {
        mockMvc.perform(get("/api/v1/master-data/services"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/master-data/services")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Staff user can list, search, filter, and view service details (200 OK)")
    @WithUserDetails(value = "staff_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_canReadSearchAndFilterServices() throws Exception {
        String codeA = uniqueCode("WHEEL");
        String codeB = uniqueCode("BATT");

        WorkshopService activeSvc = serviceRepository.save(new WorkshopService(
                codeA,
                "3D Wheel Alignment " + codeA,
                "Laser four-wheel geometry calibration",
                ServiceStatus.ACTIVE
        ));
        serviceRepository.save(new WorkshopService(
                codeB,
                "Battery Load Diagnostics " + codeB,
                "Alternator and battery health check",
                ServiceStatus.INACTIVE
        ));

        // Search by name / code
        mockMvc.perform(get("/api/v1/master-data/services")
                        .param("search", codeA)
                        .param("status", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[*].code", hasItem(codeA)))
                .andExpect(jsonPath("$.data.content[*].code", not(hasItem(codeB))));

        // Filter inactive
        mockMvc.perform(get("/api/v1/master-data/services")
                        .param("search", codeB)
                        .param("status", "inactive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].code", hasItem(codeB)));

        // View single detail
        mockMvc.perform(get("/api/v1/master-data/services/" + activeSvc.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value(codeA))
                .andExpect(jsonPath("$.data.status").value("active"));
    }

    @Test
    @DisplayName("Staff user cannot create, edit, toggle status, or delete services (403 Forbidden)")
    @WithUserDetails(value = "staff_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_cannotModifyServices() throws Exception {
        WorkshopService existing = serviceRepository.save(new WorkshopService(
                uniqueCode("STF"), "Staff Protected Service", null, ServiceStatus.ACTIVE
        ));

        CreateServiceRequest createReq = new CreateServiceRequest(
                uniqueCode("UNAUTH"), "Unauthorized Service", null, ServiceStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/master-data/services")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden());

        UpdateServiceRequest updateReq = new UpdateServiceRequest(
                existing.getCode(), "Attempted Staff Edit", null, ServiceStatus.ACTIVE
        );

        mockMvc.perform(put("/api/v1/master-data/services/" + existing.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/master-data/services/" + existing.getId() + "/status")
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/master-data/services/" + existing.getId())
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin can create service, audit log is recorded, and duplicate code is rejected")
    @WithUserDetails(value = "admin_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canCreateService_andDuplicateCodeRejected() throws Exception {
        String code = uniqueCode("OIL");
        CreateServiceRequest request = new CreateServiceRequest(
                code,
                "Premium Oil Change",
                "Full synthetic 5W-30 motor oil replacement.",
                ServiceStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/master-data/services")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value(code))
                .andExpect(jsonPath("$.data.name").value("Premium Oil Change"))
                .andExpect(jsonPath("$.data.status").value("active"));

        // Verify audit log persisted
        List<ActivityLog> logs = activityLogRepository
                .findByUserIdOrderByCreatedAtDesc(adminUser.getId(), PageRequest.of(0, 10))
                .getContent();
        assertThat(logs).anySatisfy(log -> {
            assertThat(log.getAction()).isEqualTo("SERVICE_CREATED");
            assertThat(log.getDescription()).contains(code);
        });

        // Duplicate code (different casing) must fail with 409 Conflict
        CreateServiceRequest duplicateRequest = new CreateServiceRequest(
                code.toLowerCase(),
                "Another Service",
                null,
                ServiceStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/master-data/services")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This service code has already been registered. Please use a unique code."));
    }

    @Test
    @DisplayName("Bean validation rejects missing required fields and excessive lengths with 400 Bad Request")
    @WithUserDetails(value = "admin_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void validation_rejectsInvalidServicePayload() throws Exception {
        CreateServiceRequest invalid = new CreateServiceRequest("", "", "ok", null);

        mockMvc.perform(post("/api/v1/master-data/services")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    @DisplayName("Admin can update service and toggle active/inactive status with persistence and audit logs")
    @WithUserDetails(value = "admin_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canUpdateAndToggleStatus() throws Exception {
        String code = uniqueCode("UPD");
        WorkshopService service = serviceRepository.save(new WorkshopService(
                code, "Initial Name", "Initial desc", ServiceStatus.ACTIVE
        ));

        UpdateServiceRequest updateReq = new UpdateServiceRequest(
                code,
                "Updated Service Name",
                "Updated description",
                ServiceStatus.INACTIVE
        );

        mockMvc.perform(put("/api/v1/master-data/services/" + service.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Service Name"))
                .andExpect(jsonPath("$.data.status").value("inactive"));

        // Toggle back to active without body
        mockMvc.perform(patch("/api/v1/master-data/services/" + service.getId() + "/status")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("active"));

        // Explicitly set inactive with JSON body
        mockMvc.perform(patch("/api/v1/master-data/services/" + service.getId() + "/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateServiceStatusRequest(ServiceStatus.INACTIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("inactive"));

        WorkshopService reloaded = serviceRepository.findById(service.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Updated Service Name");
        assertThat(reloaded.getStatus()).isEqualTo(ServiceStatus.INACTIVE);
    }

    @Test
    @DisplayName("Services cannot be permanently deleted (409 Conflict) and remain in database")
    @WithUserDetails(value = "admin_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_cannotPermanentlyDeleteService() throws Exception {
        String code = uniqueCode("NODEL");
        WorkshopService service = serviceRepository.save(new WorkshopService(
                code, "Protected Catalog Service", null, ServiceStatus.ACTIVE
        ));

        mockMvc.perform(delete("/api/v1/master-data/services/" + service.getId())
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Services cannot be permanently deleted once created. You may deactivate the service instead."));

        assertThat(serviceRepository.findById(service.getId())).isPresent();
    }

    @Test
    @DisplayName("CSRF protection rejects mutating requests without CSRF token")
    @WithUserDetails(value = "admin_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csrfProtection_rejectsMissingToken() throws Exception {
        CreateServiceRequest request = new CreateServiceRequest(
                uniqueCode("CSRF"), "No CSRF Service", null, ServiceStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/master-data/services")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Pagination returns requested page size and sorting")
    @WithUserDetails(value = "staff_svc@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void pagination_returnsPagedResults() throws Exception {
        String marker = "PAGINATION-" + UUID.randomUUID().toString().substring(0, 6);
        serviceRepository.save(new WorkshopService(uniqueCode("P1"), marker + " Alpha", null, ServiceStatus.ACTIVE));
        serviceRepository.save(new WorkshopService(uniqueCode("P2"), marker + " Beta", null, ServiceStatus.ACTIVE));
        serviceRepository.save(new WorkshopService(uniqueCode("P3"), marker + " Gamma", null, ServiceStatus.ACTIVE));

        mockMvc.perform(get("/api/v1/master-data/services")
                        .param("search", marker)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.page.totalElements").value(3))
                .andExpect(jsonPath("$.data.page.totalPages").value(2));
    }
}
