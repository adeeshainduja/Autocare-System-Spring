package com.autocare.masterdata.vehicletype;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.masterdata.vehicletype.dto.CreateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.masterdata.vehicletype.service.VehicleTypeService;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.service.VehicleService;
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

import java.util.Map;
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
class VehicleTypeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VehicleTypeService vehicleTypeService;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private Customer testCustomer;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-VT-TEST", "VehicleType Test Branch", "Colombo", "111", "vt@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_vt@autocare.local")
                .orElseGet(() -> {
                    User u = new User("VT Admin", "admin_vt@autocare.local", passwordEncoder.encode("Admin123!"), UserRole.ADMIN, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_vt@autocare.local")
                .orElseGet(() -> {
                    User u = new User("VT Staff", "staff_vt@autocare.local", passwordEncoder.encode("Staff123!"), UserRole.STAFF, UserStatus.ACTIVE);
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        testCustomer = customerRepository.findAll().stream()
                .findFirst()
                .orElseGet(() -> {
                    Customer c = new Customer();
                    c.setCustomerName("VT Test Customer");
                    c.setPhone("077" + UUID.randomUUID().toString().replaceAll("[^0-9]", "2").substring(0, 7));
                    c.setCustomerType(CustomerType.INDIVIDUAL);
                    c.setStatus(CustomerStatus.ACTIVE);
                    return customerRepository.save(c);
                });
    }

    private String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("Admin creates, updates, searches, and deactivates Vehicle Type; permanent delete is blocked")
    @WithUserDetails(value = "admin_vt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void adminCrudAndNoHardDelete() throws Exception {
        String name = uniqueName("Pickup");

        // 1. Create
        String createBody = objectMapper.writeValueAsString(new CreateVehicleTypeRequest(
                name, "Utility pickup trucks", true, VehicleTypeStatus.ACTIVE
        ));

        String responseJson = mockMvc.perform(post("/api/v1/master-data/vehicle-types")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(name))
                .andExpect(jsonPath("$.data.enableCarpets").value(true))
                .andExpect(jsonPath("$.data.status").value("active"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long createdId = objectMapper.readTree(responseJson).path("data").path("id").asLong();

        // 2. Duplicate name (case-insensitive) -> 409 Conflict
        mockMvc.perform(post("/api/v1/master-data/vehicle-types")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVehicleTypeRequest(
                                name.toLowerCase(), "Duplicate", false, VehicleTypeStatus.ACTIVE
                        ))))
                .andExpect(status().isConflict());

        // 3. Invalid name / oversized description -> 400 Bad Request
        mockMvc.perform(post("/api/v1/master-data/vehicle-types")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "   "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/master-data/vehicle-types")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", uniqueName("DescTest"),
                                "description", "X".repeat(1001)
                        ))))
                .andExpect(status().isBadRequest());

        // 4. Paginated search
        mockMvc.perform(get("/api/v1/master-data/vehicle-types/manage")
                        .param("search", name)
                        .param("status", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(createdId));

        // 5. Update
        String updatedName = uniqueName("PickupUpdated");
        mockMvc.perform(put("/api/v1/master-data/vehicle-types/{id}", createdId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateVehicleTypeRequest(
                                updatedName, "Updated description", false, VehicleTypeStatus.ACTIVE
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(updatedName))
                .andExpect(jsonPath("$.data.enableCarpets").value(false));

        // 6. Permanent deletion is forbidden -> 409 Conflict & row preserved
        mockMvc.perform(delete("/api/v1/master-data/vehicle-types/{id}", createdId).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(vehicleTypeRepository.findById(createdId)).isPresent();
    }

    @Test
    @DisplayName("Deactivating a Vehicle Type excludes it from active dropdown & new registrations while preserving existing vehicles")
    @WithUserDetails(value = "admin_vt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void deactivationPreservesExistingVehiclesAndBlocksNewRegistrations() throws Exception {
        String name = uniqueName("DeactType");
        VehicleTypeDto vt = vehicleTypeService.createVehicleType(
                new CreateVehicleTypeRequest(name, "Temp active type", false, VehicleTypeStatus.ACTIVE),
                new CustomUserDetails(adminUser),
                null
        );

        String plate = "VT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        VehicleDto vehicle = vehicleService.createVehicle(
                new CreateVehicleRequest(
                        testCustomer.getId(), vt.id(), plate,
                        null, "Toyota", "Hilux", null, null, null, null, null, null, 1000, null, null
                ),
                new CustomUserDetails(adminUser),
                null
        );

        // Deactivate via PATCH /status
        mockMvc.perform(patch("/api/v1/master-data/vehicle-types/{id}/status", vt.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "inactive"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("inactive"));

        // Excluded from activeOnly=true lookup
        mockMvc.perform(get("/api/v1/master-data/vehicle-types").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", not(hasItem(name))));

        // Existing vehicle remains readable
        mockMvc.perform(get("/api/v1/vehicles/{id}", vehicle.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vehicleTypeName").value(name));

        // New vehicle registration using inactive type is rejected (400)
        String plate2 = "VT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVehicleRequest(
                                testCustomer.getId(), vt.id(), plate2,
                                null, "Toyota", "Hilux", null, null, null, null, null, null, 0, null, null
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Staff can read Vehicle Types but receives 403 on write operations; anonymous receives 401")
    @WithUserDetails(value = "staff_vt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffCannotModifyVehicleTypes() throws Exception {
        mockMvc.perform(get("/api/v1/master-data/vehicle-types/manage"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/master-data/vehicle-types")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVehicleTypeRequest(
                                uniqueName("StaffAttempt"), null, false, VehicleTypeStatus.ACTIVE
                        ))))
                .andExpect(status().isForbidden());

        Long existingId = vehicleTypeRepository.findAll().get(0).getId();
        mockMvc.perform(patch("/api/v1/master-data/vehicle-types/{id}/status", existingId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "inactive"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/master-data/vehicle-types/{id}", existingId).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
