package com.autocare.vehicle;

import com.autocare.audit.entity.ActivityLog;
import com.autocare.audit.repository.ActivityLogRepository;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.dto.CreateVehicleRequest;
import com.autocare.vehicle.dto.UpdateVehicleRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.service.VehicleService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VehicleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User staffUser;
    private Customer testCustomer;
    private VehicleType activeType;
    private VehicleType inactiveType;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-VEH-TEST", "Vehicle Test Branch", "Colombo", "111", "veh@test.local", true, true)
                ));

        staffUser = userRepository.findByEmail("staff_veh@autocare.local").orElseGet(() -> {
            User u = new User("Vehicle Staff", "staff_veh@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        activeType = vehicleTypeRepository.findByStatusOrderByNameAsc(VehicleTypeStatus.ACTIVE)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    VehicleType vt = new VehicleType();
                    vt.setName("Test Sedan " + UUID.randomUUID().toString().substring(0, 6));
                    vt.setStatus(VehicleTypeStatus.ACTIVE);
                    return vehicleTypeRepository.save(vt);
                });

        inactiveType = vehicleTypeRepository.findAllByOrderByNameAsc()
                .stream()
                .filter(vt -> !vt.isActive())
                .findFirst()
                .orElseGet(() -> {
                    VehicleType vt = new VehicleType();
                    vt.setName("Inactive Type " + UUID.randomUUID().toString().substring(0, 6));
                    vt.setStatus(VehicleTypeStatus.INACTIVE);
                    return vehicleTypeRepository.save(vt);
                });

        testCustomer = new Customer();
        testCustomer.setCustomerName("Vehicle Owner " + UUID.randomUUID().toString().substring(0, 6));
        testCustomer.setPhone("07" + String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits())).substring(0, 8));
        testCustomer.setCustomerType(CustomerType.INDIVIDUAL);
        testCustomer.setStatus(CustomerStatus.ACTIVE);
        testCustomer = customerRepository.save(testCustomer);
    }

    private String uniquePlate() {
        return "CA-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("Unauthenticated requests to vehicle endpoints return 401")
    void unauthenticated_cannotAccessVehicles() throws Exception {
        mockMvc.perform(get("/api/v1/vehicles"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Registers vehicle, normalizes number, updates customer count/list, and searches by number")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void registerVehicle_normalizesIntegratesWithCustomerAndSearches() throws Exception {
        String rawPlate = uniquePlate().toLowerCase().replace("-", " ");
        String expectedNormalized = rawPlate.replaceAll("[^A-Za-z0-9]", "").toUpperCase();

        CreateVehicleRequest request = new CreateVehicleRequest(
                testCustomer.getId(),
                activeType.getId(),
                rawPlate,
                null,
                "Toyota",
                "Corolla",
                "2021",
                "Pearl White",
                "CHS-12345",
                "ENG-67890",
                "Kamal",
                "0775554444",
                45000,
                50000,
                "Regular maintenance"
        );

        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.vehicleNumberNormalized").value(expectedNormalized))
                .andExpect(jsonPath("$.data.makeModel").value("Toyota Corolla"))
                .andExpect(jsonPath("$.data.customerId").value(testCustomer.getId()))
                .andExpect(jsonPath("$.data.vehicleTypeName").value(activeType.getName()));

        // Verify audit log
        List<ActivityLog> logs = activityLogRepository
                .findByUserIdOrderByCreatedAtDesc(staffUser.getId(), PageRequest.of(0, 10))
                .getContent();
        assertThat(logs).anySatisfy(log -> {
            assertThat(log.getAction()).isEqualTo("VEHICLE_CREATED");
            assertThat(log.getDescription()).contains(expectedNormalized);
        });

        // Verify customer vehicle count & linked vehicle list integration
        mockMvc.perform(get("/api/v1/customers/" + testCustomer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vehicleCount").value(1));

        mockMvc.perform(get("/api/v1/customers/" + testCustomer.getId() + "/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].vehicleNumberNormalized").value(expectedNormalized));

        // Verify normalized lookup endpoint
        mockMvc.perform(get("/api/v1/vehicles/search")
                        .param("number", expectedNormalized.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exists").value(true))
                .andExpect(jsonPath("$.data.vehicle.vehicleNumberNormalized").value(expectedNormalized));

        // Duplicate normalized registration rejected with 409 Conflict
        CreateVehicleRequest duplicate = new CreateVehicleRequest(
                testCustomer.getId(),
                activeType.getId(),
                expectedNormalized,
                null, "Honda", "Civic", null, null, null, null, null, null, 0, null, null
        );

        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Rejects nonexistent customer, inactive vehicle type, and negative mileage")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void validation_rejectsInvalidReferencesAndNegativeMileage() throws Exception {
        CreateVehicleRequest invalidCustomer = new CreateVehicleRequest(
                999999L, activeType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, 100, null, null
        );
        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCustomer)))
                .andExpect(status().isNotFound());

        CreateVehicleRequest inactiveVt = new CreateVehicleRequest(
                testCustomer.getId(), inactiveType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, 100, null, null
        );
        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inactiveVt)))
                .andExpect(status().isBadRequest());

        CreateVehicleRequest negativeMileage = new CreateVehicleRequest(
                testCustomer.getId(), activeType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, -5, null, null
        );
        mockMvc.perform(post("/api/v1/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negativeMileage)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("currentMileage")));
    }

    @Test
    @DisplayName("Vehicle update modifies permitted fields while preserving customer ownership")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void updateVehicle_updatesPermittedFields() throws Exception {
        String plate = uniquePlate();
        CustomUserDetails actor = new CustomUserDetails(staffUser);
        VehicleDto created = vehicleService.createVehicle(
                new CreateVehicleRequest(
                        testCustomer.getId(), activeType.getId(), plate,
                        null, "Nissan", "Sunny", "2018", "Silver", null, null, null, null, 30000, 35000, null
                ),
                actor,
                null
        );

        UpdateVehicleRequest updateReq = new UpdateVehicleRequest(
                activeType.getId(),
                plate,
                null,
                "Nissan",
                "Sunny FB15",
                "2018",
                "Metallic Silver",
                "CHS-UPD",
                null,
                "Saman",
                "0712223333",
                36000,
                41000,
                "Updated mileage",
                created.version()
        );

        mockMvc.perform(put("/api/v1/vehicles/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerId").value(testCustomer.getId()))
                .andExpect(jsonPath("$.data.currentMileage").value(36000))
                .andExpect(jsonPath("$.data.driverName").value("Saman"));
    }

    @Test
    @DisplayName("Concurrent duplicate vehicle inserts are safely rejected by DB unique constraint (1 created, 1 conflict)")
    void concurrentDuplicateVehicleInserts_handledSafelyByDatabase() throws Exception {
        String plateA = uniquePlate();
        String plateB = plateA.replace("-", " ").toLowerCase();
        CustomUserDetails actor = new CustomUserDetails(staffUser);

        CreateVehicleRequest req1 = new CreateVehicleRequest(
                testCustomer.getId(), activeType.getId(), plateA,
                null, "Toyota", "Vitz", null, null, null, null, null, null, 1000, null, null
        );
        CreateVehicleRequest req2 = new CreateVehicleRequest(
                testCustomer.getId(), activeType.getId(), plateB,
                null, "Toyota", "Vitz", null, null, null, null, null, null, 1000, null, null
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<String> task1 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                VehicleDto dto = vehicleService.createVehicle(req1, actor, null);
                return "CREATED:" + dto.id();
            } catch (ApiException ex) {
                return ex.getStatus() == HttpStatus.CONFLICT ? "CONFLICT" : "ERR:" + ex.getStatus();
            }
        };

        Callable<String> task2 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                VehicleDto dto = vehicleService.createVehicle(req2, actor, null);
                return "CREATED:" + dto.id();
            } catch (ApiException ex) {
                return ex.getStatus() == HttpStatus.CONFLICT ? "CONFLICT" : "ERR:" + ex.getStatus();
            }
        };

        Future<String> f1 = pool.submit(task1);
        Future<String> f2 = pool.submit(task2);
        ready.await(5, TimeUnit.SECONDS);
        start.countDown();

        List<String> results = new ArrayList<>();
        results.add(f1.get(10, TimeUnit.SECONDS));
        results.add(f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(results.stream().filter(r -> r.startsWith("CREATED:")).count()).isEqualTo(1);
        assertThat(results.stream().filter("CONFLICT"::equals).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("CSRF protection rejects vehicle creation without CSRF token")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csrfProtection_rejectsMissingToken() throws Exception {
        CreateVehicleRequest req = new CreateVehicleRequest(
                testCustomer.getId(), activeType.getId(), uniquePlate(),
                null, null, null, null, null, null, null, null, null, 0, null, null
        );

        mockMvc.perform(post("/api/v1/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Updating vehicle to another vehicle's normalized plate returns 409 Conflict")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void updateVehicle_duplicateNormalizedPlate_shouldReturnConflict() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(staffUser);
        String plate1 = uniquePlate();
        String plate2 = uniquePlate();

        vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), plate1, null, null, null, null, null, null, null, null, null, 0, null, null),
                actor, null
        );
        VehicleDto v2 = vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), plate2, null, null, null, null, null, null, null, null, null, 0, null, null),
                actor, null
        );

        UpdateVehicleRequest conflictingUpdate = new UpdateVehicleRequest(
                activeType.getId(),
                plate1.replace("-", " ").toLowerCase(),
                null, null, null, null, null, null, null, null, null, 100, null, null,
                v2.version()
        );

        mockMvc.perform(put("/api/v1/vehicles/" + v2.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictingUpdate)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Normal vehicle edit ignores injected customerId and preserves existing ownership")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void updateVehicle_cannotReassignCustomerViaEditPayload() throws Exception {
        Customer otherCustomer = new Customer();
        otherCustomer.setCustomerName("Other Owner");
        otherCustomer.setPhone("07" + String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits())).substring(0, 8));
        otherCustomer.setCustomerType(CustomerType.INDIVIDUAL);
        otherCustomer.setStatus(CustomerStatus.ACTIVE);
        otherCustomer = customerRepository.save(otherCustomer);

        CustomUserDetails actor = new CustomUserDetails(staffUser);
        String plate = uniquePlate();
        VehicleDto created = vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), plate, null, null, null, null, null, null, null, null, null, 0, null, null),
                actor, null
        );

        Map<String, Object> tamperedPayload = Map.of(
                "customerId", otherCustomer.getId(),
                "vehicleTypeId", activeType.getId(),
                "vehicleNumber", plate,
                "currentMileage", 500,
                "expectedVersion", created.version()
        );

        mockMvc.perform(put("/api/v1/vehicles/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tamperedPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerId").value(testCustomer.getId()));
    }

    @Test
    @DisplayName("PUT /api/v1/vehicles/{id} rejects omitted expectedVersion (400), stale version (409), and concurrent edits")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void updateVehicle_requiresExpectedVersionAndPreventsConcurrentOverwrite() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(staffUser);
        String plate = uniquePlate();
        VehicleDto created = vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), plate, null, null, null, null, null, null, null, null, null, 100, null, null),
                actor, null
        );

        // Omitted expectedVersion -> 400 Bad Request
        mockMvc.perform(put("/api/v1/vehicles/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "vehicleTypeId", activeType.getId(),
                                "vehicleNumber", plate,
                                "currentMileage", 200
                        ))))
                .andExpect(status().isBadRequest());

        // Stale expectedVersion -> 409 Conflict
        mockMvc.perform(put("/api/v1/vehicles/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "vehicleTypeId", activeType.getId(),
                                "vehicleNumber", plate,
                                "currentMileage", 200,
                                "expectedVersion", created.version() + 99
                        ))))
                .andExpect(status().isConflict());

        // Concurrent updates with same expectedVersion -> exactly 1 succeeds and 1 returns 409 Conflict
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (int mileage : List.of(300, 400)) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    return vehicleService.updateVehicle(
                            created.id(),
                            new UpdateVehicleRequest(
                                    activeType.getId(), plate, null, null, null, null, null, null, null, null, null,
                                    mileage, null, null, created.version()
                            ),
                            actor,
                            null
                    );
                } catch (Exception ex) {
                    return ex;
                }
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<Object> f : futures) {
            Object result = f.get(10, TimeUnit.SECONDS);
            if (result instanceof VehicleDto) {
                successes++;
            } else if (result instanceof ApiException apiEx && apiEx.getStatus() == HttpStatus.CONFLICT) {
                conflicts++;
            }
        }
        pool.shutdownNow();

        assertThat(successes).isEqualTo(1);
        assertThat(conflicts).isEqualTo(1);
    }

    @Test
    @DisplayName("Vehicle lookup handles missing, blank, invalid, oversized, and nonexistent plates")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void searchByNumber_handlesEdgeCasesAndNonexistent() throws Exception {
        mockMvc.perform(get("/api/v1/vehicles/search"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/vehicles/search").param("number", "   "))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/vehicles/search").param("number", "---"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/vehicles/search").param("number", "A".repeat(51)))
                .andExpect(status().isBadRequest());

        String nonexistent = uniquePlate();
        mockMvc.perform(get("/api/v1/vehicles/search").param("number", nonexistent.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exists").value(false))
                .andExpect(jsonPath("$.data.normalized").value(nonexistent.replace("-", "")));
    }

    @Test
    @DisplayName("Batch customer listing returns accurate vehicle counts and MySQL unique index exists")
    @WithUserDetails(value = "staff_veh@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void batchCustomerVehicleCount_andMysqlUniqueIndexVerified() throws Exception {
        CustomUserDetails actor = new CustomUserDetails(staffUser);
        vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, 0, null, null),
                actor, null
        );
        vehicleService.createVehicle(
                new CreateVehicleRequest(testCustomer.getId(), activeType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, 0, null, null),
                actor, null
        );

        mockMvc.perform(get("/api/v1/customers").param("search", testCustomer.getPhone()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].vehicleCount").value(2));

        Integer uniqueIndexCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.STATISTICS " +
                        "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vehicles' " +
                        "AND INDEX_NAME = 'uk_vehicles_number_normalized' AND NON_UNIQUE = 0",
                Integer.class
        );
        assertThat(uniqueIndexCount).isEqualTo(1);
    }
}
