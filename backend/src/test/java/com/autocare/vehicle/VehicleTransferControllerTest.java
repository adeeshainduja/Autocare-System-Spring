package com.autocare.vehicle;

import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.company.dto.CompanyDto;
import com.autocare.company.dto.CreateCompanyRequest;
import com.autocare.company.dto.RegisterCompanyVehicleRequest;
import com.autocare.company.entity.PaymentTerms;
import com.autocare.company.service.CompanyFleetService;
import com.autocare.company.service.CompanyService;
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
import com.autocare.vehicle.dto.TransferVehicleOwnershipRequest;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.repository.VehicleOwnershipHistoryRepository;
import com.autocare.vehicle.service.VehicleTransferService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VehicleTransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CompanyService companyService;

    @Autowired
    private CompanyFleetService companyFleetService;

    @Autowired
    private VehicleTransferService vehicleTransferService;

    @Autowired
    private VehicleOwnershipHistoryRepository historyRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private VehicleType activeType;
    private CompanyDto companyA;
    private CompanyDto companyB;
    private CompanyDto companyC;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-TRF-TEST", "Transfer Test Branch", "Colombo", "111", "trf@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_trf@autocare.local")
                .orElseGet(() -> {
                    User u = new User(
                            "Transfer Admin",
                            "admin_trf@autocare.local",
                            passwordEncoder.encode("Admin123!"),
                            UserRole.ADMIN,
                            UserStatus.ACTIVE
                    );
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        userRepository.findByEmail("staff_trf@autocare.local")
                .orElseGet(() -> {
                    User u = new User(
                            "Transfer Staff",
                            "staff_trf@autocare.local",
                            passwordEncoder.encode("Staff123!"),
                            UserRole.STAFF,
                            UserStatus.ACTIVE
                    );
                    u.getBranches().add(branch);
                    return userRepository.save(u);
                });

        activeType = vehicleTypeRepository.findByStatusOrderByNameAsc(VehicleTypeStatus.ACTIVE)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    VehicleType vt = new VehicleType();
                    vt.setName("Sedan " + uniqueSuffix());
                    vt.setStatus(VehicleTypeStatus.ACTIVE);
                    return vehicleTypeRepository.save(vt);
                });

        companyA = createCompany("Alpha Fleet");
        companyB = createCompany("Beta Fleet");
        companyC = createCompany("Gamma Fleet");
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private CompanyDto createCompany(String prefix) {
        String tag = uniqueSuffix();
        CreateCompanyRequest req = new CreateCompanyRequest(
                prefix + " " + tag,
                "BRN-" + tag,
                null,
                "Contact " + tag,
                "077" + (1000000 + Math.abs(tag.hashCode() % 8999999)),
                prefix.toLowerCase().replace(" ", "") + tag + "@corp.local",
                "Colombo",
                null,
                CustomerStatus.ACTIVE,
                new BigDecimal("250000.00"),
                PaymentTerms.DAYS_30,
                null
        );
        return companyService.createCompany(req, new CustomUserDetails(adminUser), null);
    }

    private VehicleDto registerVehicle(CompanyDto company) {
        String tag = UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        RegisterCompanyVehicleRequest req = new RegisterCompanyVehicleRequest(
                activeType.getId(),
                "TRF-" + tag,
                null,
                "Toyota",
                "Corolla",
                "2023",
                "White",
                null,
                null,
                "Driver A",
                "0771234567",
                12000,
                17000,
                "Initial fleet registration"
        );
        return companyFleetService.registerCompanyVehicle(
                company.id(), req, new CustomUserDetails(adminUser), null
        );
    }

    @Test
    @DisplayName("POST /api/v1/vehicles/{id}/transfer transfers ownership for Admin and records immutable history")
    @WithUserDetails(value = "admin_trf@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void adminTransferSucceedsAndRecordsHistory() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);

        Map<String, Object> payload = Map.of(
                "targetCustomerId", companyB.id(),
                "expectedCurrentCustomerId", companyA.id(),
                "expectedVersion", vehicle.version(),
                "reason", "Corporate subsidiary acquisition"
        );

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(vehicle.id()))
                .andExpect(jsonPath("$.data.vehicleNumber").value(vehicle.vehicleNumber()))
                .andExpect(jsonPath("$.data.customerId").value(companyB.id()))
                .andExpect(jsonPath("$.data.version").value(vehicle.version() + 1));

        // Verify paginated ownership history endpoint (Admin)
        mockMvc.perform(get("/api/v1/vehicles/{id}/ownership-history", vehicle.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.page.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].previousCustomerId").value(companyA.id()))
                .andExpect(jsonPath("$.data.content[0].newCustomerId").value(companyB.id()))
                .andExpect(jsonPath("$.data.content[0].transferredByName").value("Transfer Admin"))
                .andExpect(jsonPath("$.data.content[0].reason").value("Corporate subsidiary acquisition"));

        // Verify vehicle counts updated on both companies
        CustomUserDetails adminPrincipal = new CustomUserDetails(adminUser);
        assertThat(companyService.getCompanyById(companyA.id(), adminPrincipal).vehicleCount()).isEqualTo(0L);
        assertThat(companyService.getCompanyById(companyB.id(), adminPrincipal).vehicleCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("POST /api/v1/vehicles/{id}/transfer and GET ownership-history return 403 for Staff user")
    @WithUserDetails(value = "staff_trf@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staffCannotTransferVehicle() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);
        Map<String, Object> payload = Map.of(
                "targetCustomerId", companyB.id(),
                "expectedCurrentCustomerId", companyA.id(),
                "expectedVersion", vehicle.version(),
                "reason", "Unauthorized staff transfer attempt"
        );

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/vehicles/{id}/ownership-history", vehicle.id()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Transfer and ownership-history return 401 when unauthenticated and 403 without CSRF")
    void unauthenticatedAndMissingCsrfRejected() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);
        Map<String, Object> payload = Map.of(
                "targetCustomerId", companyB.id(),
                "expectedCurrentCustomerId", companyA.id(),
                "expectedVersion", vehicle.version(),
                "reason", "Unauthenticated attempt"
        );

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/vehicles/{id}/ownership-history", vehicle.id()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/vehicles/{id}/transfer validates 404, 400 non-company/inactive, and 409 conflicts")
    @WithUserDetails(value = "admin_trf@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void transferValidationAndConflictCases() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);

        // 400 blank / whitespace-only transfer reason
        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", companyB.id(),
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "   "
                        ))))
                .andExpect(status().isBadRequest());

        // 404 nonexistent target customer
        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", 999999999L,
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isNotFound());

        // 400 non-company (INDIVIDUAL) target customer
        Customer individual = new Customer();
        individual.setCustomerType(CustomerType.INDIVIDUAL);
        individual.setCustomerName("Individual Owner");
        individual.setPhone("077" + UUID.randomUUID().toString().replaceAll("[^0-9]", "1").substring(0, 7));
        individual.setStatus(CustomerStatus.ACTIVE);
        individual = customerRepository.save(individual);

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", individual.getId(),
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isBadRequest());

        // 400 inactive company target
        Customer inactiveComp = customerRepository.findById(companyC.id()).orElseThrow();
        inactiveComp.setStatus(CustomerStatus.INACTIVE);
        customerRepository.save(inactiveComp);

        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", companyC.id(),
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isBadRequest());

        // 409 same-owner transfer
        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", companyA.id(),
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isConflict());

        // 409 stale expectedCurrentCustomerId
        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", companyB.id(),
                                "expectedCurrentCustomerId", companyB.id(),
                                "expectedVersion", vehicle.version(),
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isConflict());

        // 409 stale expectedVersion
        mockMvc.perform(post("/api/v1/vehicles/{id}/transfer", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetCustomerId", companyB.id(),
                                "expectedCurrentCustomerId", companyA.id(),
                                "expectedVersion", vehicle.version() + 99,
                                "reason", "Valid reason"
                        ))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Concurrent MySQL ownership transfers allow exactly one success and reject competing transfer with 409")
    void concurrentTransfersAllowOnlyOneSuccess() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);
        CustomUserDetails principal = new CustomUserDetails(adminUser);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Object>> futures = new ArrayList<>();
        List<Long> targetIds = List.of(companyB.id(), companyC.id());

        for (Long targetId : targetIds) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    return vehicleTransferService.transferOwnership(
                            vehicle.id(),
                            new TransferVehicleOwnershipRequest(
                                    targetId,
                                    companyA.id(),
                                    vehicle.version(),
                                    "Concurrent transfer race"
                            ),
                            principal,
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
        assertThat(historyRepository.findByVehicleIdWithDetails(vehicle.id(), PageRequest.of(0, 10)).getTotalElements())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("PUT /api/v1/vehicles/{id} cannot alter ownership and rejects stale expectedVersion with 409")
    @WithUserDetails(value = "admin_trf@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void updateEndpointCannotChangeOwnershipAndEnforcesExpectedVersion() throws Exception {
        VehicleDto vehicle = registerVehicle(companyA);

        // Stale expectedVersion returns 409 Conflict
        mockMvc.perform(put("/api/v1/vehicles/{id}", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "vehicleTypeId", activeType.getId(),
                                "vehicleNumber", vehicle.vehicleNumber(),
                                "currentMileage", 13000,
                                "expectedVersion", vehicle.version() + 5
                        ))))
                .andExpect(status().isConflict());

        // Matching expectedVersion succeeds and preserves original owner
        mockMvc.perform(put("/api/v1/vehicles/{id}", vehicle.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "vehicleTypeId", activeType.getId(),
                                "vehicleNumber", vehicle.vehicleNumber(),
                                "customerId", companyB.id(),
                                "currentMileage", 13000,
                                "expectedVersion", vehicle.version()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerId").value(companyA.id()))
                .andExpect(jsonPath("$.data.version").value(vehicle.version() + 1));
    }
}
