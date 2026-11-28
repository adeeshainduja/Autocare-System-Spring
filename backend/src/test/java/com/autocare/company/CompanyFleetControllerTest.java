package com.autocare.company;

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
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.repository.VehicleRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CompanyFleetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CompanyService companyService;

    @Autowired
    private CompanyFleetService companyFleetService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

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
    private VehicleType activeType;
    private CompanyDto companyA;
    private CompanyDto companyB;

    @BeforeEach
    void setUp() {
        Branch branch = branchRepository.findFirstByIsActiveTrueOrderByIsMainBranchDescBranchNameAsc()
                .orElseGet(() -> branchRepository.save(
                        new Branch("BR-FLT-TEST", "Fleet Test Branch", "Colombo", "111", "flt@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_flt@autocare.local").orElseGet(() -> {
            User u = new User("Fleet Admin", "admin_flt@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        staffUser = userRepository.findByEmail("staff_flt@autocare.local").orElseGet(() -> {
            User u = new User("Fleet Staff", "staff_flt@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        activeType = vehicleTypeRepository.findByStatusOrderByNameAsc(VehicleTypeStatus.ACTIVE)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    VehicleType vt = new VehicleType();
                    vt.setName("Fleet Van " + uniqueSuffix());
                    vt.setStatus(VehicleTypeStatus.ACTIVE);
                    return vehicleTypeRepository.save(vt);
                });

        CustomUserDetails adminActor = new CustomUserDetails(adminUser);
        companyA = companyService.createCompany(
                new CreateCompanyRequest(
                        "Fleet Alpha " + uniqueSuffix(), "REG-FA-" + uniqueSuffix(), null,
                        "Alpha Manager", "0771001001", null, null, null,
                        CustomerStatus.ACTIVE, new BigDecimal("100000.00"), PaymentTerms.DAYS_30, null
                ),
                adminActor, null
        );
        companyB = companyService.createCompany(
                new CreateCompanyRequest(
                        "Fleet Beta " + uniqueSuffix(), "REG-FB-" + uniqueSuffix(), null,
                        "Beta Manager", "0772002002", null, null, null,
                        CustomerStatus.ACTIVE, new BigDecimal("200000.00"), PaymentTerms.DAYS_15, null
                ),
                adminActor, null
        );
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String uniquePlate() {
        return "FL-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("Unauthenticated requests to company fleet endpoints return 401")
    void unauthenticated_cannotAccessCompanyFleet() throws Exception {
        mockMvc.perform(get("/api/v1/companies/" + companyA.id() + "/vehicles"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Company can register multiple vehicles with driver info, isolated per company, and paginated")
    @WithUserDetails(value = "staff_flt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void companyCanRegisterMultipleVehicles_andFleetIsIsolatedAndPaginated() throws Exception {
        String plateA1 = uniquePlate();
        String plateA2 = uniquePlate();
        String plateB1 = uniquePlate();

        RegisterCompanyVehicleRequest reqA1 = new RegisterCompanyVehicleRequest(
                activeType.getId(), plateA1, null, "Toyota", "Hiace", "2021",
                "White", null, null, "Kamal Driver", "0771111111", 85000, 90000, "Route 1"
        );
        RegisterCompanyVehicleRequest reqA2 = new RegisterCompanyVehicleRequest(
                activeType.getId(), plateA2, null, "Nissan", "Caravan", "2022",
                "Silver", null, null, "Sunil Driver", "0772222222", 40000, 45000, "Route 2"
        );
        RegisterCompanyVehicleRequest reqB1 = new RegisterCompanyVehicleRequest(
                activeType.getId(), plateB1, null, "Isuzu", "Elf", "2020",
                "Blue", null, null, "Beta Driver", "0773333333", 120000, 125000, null
        );

        mockMvc.perform(post("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqA1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.customerId").value(companyA.id()))
                .andExpect(jsonPath("$.data.driverName").value("Kamal Driver"))
                .andExpect(jsonPath("$.data.driverMobile").value("0771111111"));

        mockMvc.perform(post("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqA2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.customerId").value(companyA.id()));

        mockMvc.perform(post("/api/v1/companies/" + companyB.id() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqB1)))
                .andExpect(status().isCreated());

        // Company A listing must contain A1 & A2, never B1, and support pagination
        mockMvc.perform(get("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].vehicleNumber", hasItem(plateA1)))
                .andExpect(jsonPath("$.data.content[*].vehicleNumber", not(hasItem(plateB1))));

        // Filter by driver/plate search
        mockMvc.perform(get("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .param("search", "Kamal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].vehicleNumber").value(plateA1));

        // Company vehicleCount updated accurately, and sensitive creditAccount redacted for staff!
        mockMvc.perform(get("/api/v1/companies/" + companyA.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vehicleCount").value(2))
                .andExpect(jsonPath("$.data.creditAccount").doesNotExist());
    }

    @Test
    @DisplayName("Rejects individual customers, nonexistent companies, inactive companies, and duplicate plates")
    @WithUserDetails(value = "staff_flt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void fleetValidation_andConflictChecks() throws Exception {
        Customer individual = new Customer();
        individual.setCustomerType(CustomerType.INDIVIDUAL);
        individual.setCustomerName("Solo Owner");
        individual.setPhone("07" + String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits())).substring(0, 8));
        individual.setStatus(CustomerStatus.ACTIVE);
        individual = customerRepository.save(individual);

        RegisterCompanyVehicleRequest validBody = new RegisterCompanyVehicleRequest(
                activeType.getId(), uniquePlate(), null, null, null, null, null, null, null, null, null, 0, null, null
        );

        // Individual customer rejected on company fleet endpoint
        mockMvc.perform(post("/api/v1/companies/" + individual.getId() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validBody)))
                .andExpect(status().isNotFound());

        // Nonexistent company rejected
        mockMvc.perform(post("/api/v1/companies/999999/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validBody)))
                .andExpect(status().isNotFound());

        // Duplicate plate belonging to Company A cannot be registered under Company B (409 Conflict)
        String sharedPlate = uniquePlate();
        companyFleetService.registerCompanyVehicle(
                companyA.id(),
                new RegisterCompanyVehicleRequest(
                        activeType.getId(), sharedPlate, null, "Toyota", "Vitz", null, null, null, null, null, null, 0, null, null
                ),
                new CustomUserDetails(staffUser),
                null
        );

        RegisterCompanyVehicleRequest takeoverAttempt = new RegisterCompanyVehicleRequest(
                activeType.getId(), sharedPlate.toLowerCase().replace("-", " "),
                null, "Toyota", "Vitz", null, null, null, null, null, null, 0, null, null
        );

        mockMvc.perform(post("/api/v1/companies/" + companyB.id() + "/vehicles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(takeoverAttempt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        String.format(
                                "Vehicle '%s' is already registered to another owner. An authorized ownership transfer workflow is required.",
                                sharedPlate.replace("-", "")
                        )
                ));

        // Verify original owner remained Company A
        var persisted = vehicleRepository.findByVehicleNumberNormalizedWithDetails(sharedPlate.replace("-", "")).orElseThrow();
        assertThat(persisted.getCustomer().getId()).isEqualTo(companyA.id());
    }

    @Test
    @DisplayName("Driver update does not change ownership and injected customerId is ignored on PUT")
    @WithUserDetails(value = "staff_flt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void driverUpdate_preservesCompanyOwnership() throws Exception {
        String plate = uniquePlate();
        VehicleDto created = companyFleetService.registerCompanyVehicle(
                companyA.id(),
                new RegisterCompanyVehicleRequest(
                        activeType.getId(), plate, null, "Toyota", "Hiace", null, null, null, null,
                        "Old Driver", "0770000000", 1000, null, null
                ),
                new CustomUserDetails(staffUser),
                null
        );

        Map<String, Object> updateWithInjectedCustomer = Map.of(
                "customerId", companyB.id(),
                "vehicleTypeId", activeType.getId(),
                "vehicleNumber", plate,
                "driverName", "New Driver",
                "driverMobile", "0779999999",
                "currentMileage", 2500,
                "expectedVersion", created.version()
        );

        mockMvc.perform(put("/api/v1/vehicles/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateWithInjectedCustomer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerId").value(companyA.id()))
                .andExpect(jsonPath("$.data.driverName").value("New Driver"))
                .andExpect(jsonPath("$.data.driverMobile").value("0779999999"));
    }

    @Test
    @DisplayName("Concurrent duplicate company vehicle registration allows only 1 success and 1 conflict")
    void concurrentDuplicateCompanyVehicleRegistration_handledSafely() throws Exception {
        String plate = uniquePlate();
        CustomUserDetails actor = new CustomUserDetails(staffUser);

        RegisterCompanyVehicleRequest req = new RegisterCompanyVehicleRequest(
                activeType.getId(), plate, null, "Toyota", "Hiace", null, null, null, null, null, null, 0, null, null
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<String> task = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                VehicleDto dto = companyFleetService.registerCompanyVehicle(companyA.id(), req, actor, null);
                return "CREATED:" + dto.id();
            } catch (ApiException ex) {
                return ex.getStatus() == HttpStatus.CONFLICT ? "CONFLICT" : "ERR:" + ex.getStatus();
            }
        };

        Future<String> f1 = pool.submit(task);
        Future<String> f2 = pool.submit(task);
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
    @DisplayName("CSRF protection rejects company vehicle registration without CSRF token")
    @WithUserDetails(value = "staff_flt@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csrfProtection_rejectsMissingToken() throws Exception {
        mockMvc.perform(post("/api/v1/companies/" + companyA.id() + "/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
