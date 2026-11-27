package com.autocare.customer;

import com.autocare.audit.entity.ActivityLog;
import com.autocare.audit.repository.ActivityLogRepository;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.customer.dto.CreateCustomerRequest;
import com.autocare.customer.dto.CustomerDto;
import com.autocare.customer.dto.UpdateCustomerRequest;
import com.autocare.customer.dto.UpdateCustomerStatusRequest;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.customer.service.CustomerService;
import com.autocare.security.authentication.CustomUserDetails;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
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
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerService customerService;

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
                        new Branch("BR-CUST-TEST", "Customer Test Branch", "Colombo", "111", "cust@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_cust@autocare.local").orElseGet(() -> {
            User u = new User("Customer Admin", "admin_cust@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        staffUser = userRepository.findByEmail("staff_cust@autocare.local").orElseGet(() -> {
            User u = new User("Customer Staff", "staff_cust@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });
    }

    private String uniquePhone() {
        return "07" + String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits())).substring(0, 8);
    }

    @Test
    @DisplayName("Unauthenticated requests to customer APIs are rejected with 401")
    void unauthenticated_cannotAccessCustomers() throws Exception {
        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Authorized staff can register individual customer and duplicate phone is rejected with 409")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_canCreateIndividualCustomer_andDuplicatePhoneRejected() throws Exception {
        String phone = uniquePhone();
        CreateCustomerRequest request = new CreateCustomerRequest(
                "Kasun Perera",
                phone,
                "kasun@example.com",
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                "124 Galle Road, Colombo 03",
                "Prefers morning slots",
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.customerName").value("Kasun Perera"))
                .andExpect(jsonPath("$.data.phone").value(phone))
                .andExpect(jsonPath("$.data.customerType").value("individual"))
                .andExpect(jsonPath("$.data.status").value("active"))
                .andExpect(jsonPath("$.data.vehicleCount").value(0));

        // Verify audit log persisted
        List<ActivityLog> logs = activityLogRepository
                .findByUserIdOrderByCreatedAtDesc(staffUser.getId(), PageRequest.of(0, 10))
                .getContent();
        assertThat(logs).anySatisfy(log -> {
            assertThat(log.getAction()).isEqualTo("CUSTOMER_CREATED");
            assertThat(log.getModule()).isEqualTo("Customers");
        });

        // Duplicate phone must fail with 409 Conflict
        CreateCustomerRequest duplicate = new CreateCustomerRequest(
                "Someone Else",
                phone,
                null,
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                null,
                null,
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Company customer registration works and validates companyName")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_canCreateCompanyCustomer_andRequiresCompanyName() throws Exception {
        CreateCustomerRequest invalidCompany = new CreateCustomerRequest(
                "Nimal Silva",
                uniquePhone(),
                "fleet@ceylon.lk",
                CustomerType.COMPANY,
                "",
                "PV-12345",
                "TIN-999",
                "Colombo 02",
                null,
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCompany)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Company Name is required when customer type is Company."));

        String phone = uniquePhone();
        CreateCustomerRequest validCompany = new CreateCustomerRequest(
                "Nimal Silva",
                phone,
                "fleet@ceylon.lk",
                CustomerType.COMPANY,
                "Ceylon Logistics Ltd",
                "PV-12345",
                "TIN-999",
                "Colombo 02",
                "Corporate fleet",
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validCompany)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.customerType").value("company"))
                .andExpect(jsonPath("$.data.companyName").value("Ceylon Logistics Ltd"))
                .andExpect(jsonPath("$.data.registrationNumber").value("PV-12345"));
    }

    @Test
    @DisplayName("Bean validation rejects missing customerName, phone, or invalid email")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void validation_rejectsInvalidCustomerFields() throws Exception {
        CreateCustomerRequest invalid = new CreateCustomerRequest(
                "",
                "",
                "not-an-email",
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                null,
                null,
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    @DisplayName("Search, type/status filtering, pagination, and safe sort validation work correctly")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void listCustomers_searchFilterAndPagination() throws Exception {
        String marker = "SRCH-" + UUID.randomUUID().toString().substring(0, 6);

        Customer c1 = new Customer();
        c1.setCustomerName(marker + " Individual");
        c1.setPhone(uniquePhone());
        c1.setCustomerType(CustomerType.INDIVIDUAL);
        c1.setStatus(CustomerStatus.ACTIVE);
        customerRepository.save(c1);

        Customer c2 = new Customer();
        c2.setCustomerName(marker + " Rep");
        c2.setCompanyName(marker + " Holdings");
        c2.setPhone(uniquePhone());
        c2.setCustomerType(CustomerType.COMPANY);
        c2.setStatus(CustomerStatus.INACTIVE);
        customerRepository.save(c2);

        mockMvc.perform(get("/api/v1/customers")
                        .param("search", marker)
                        .param("customerType", "company")
                        .param("status", "inactive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", hasItem(c2.getId().intValue())))
                .andExpect(jsonPath("$.data.content[*].id", not(hasItem(c1.getId().intValue()))));

        mockMvc.perform(get("/api/v1/customers")
                        .param("search", marker)
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.page.totalElements").value(2));

        // Disallowed sort property rejected safely
        mockMvc.perform(get("/api/v1/customers")
                        .param("sort", "nonExistentField,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Customer update works and status activation/deactivation is restricted to Admin")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_canUpdateCustomer_butCannotChangeStatus() throws Exception {
        Customer customer = new Customer();
        customer.setCustomerName("Original Name");
        customer.setPhone(uniquePhone());
        customer.setCustomerType(CustomerType.INDIVIDUAL);
        customer.setStatus(CustomerStatus.ACTIVE);
        Customer saved = customerRepository.save(customer);

        UpdateCustomerRequest updateReq = new UpdateCustomerRequest(
                "Updated Name",
                saved.getPhone(),
                "updated@example.com",
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                "New Address",
                "Updated note",
                false
        );

        mockMvc.perform(put("/api/v1/customers/" + saved.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerName").value("Updated Name"))
                .andExpect(jsonPath("$.data.smsConsent").value(false));

        // Staff cannot change status -> 403 Forbidden
        mockMvc.perform(patch("/api/v1/customers/" + saved.getId() + "/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCustomerStatusRequest(CustomerStatus.INACTIVE))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin can activate/deactivate customer and view linked vehicles endpoint")
    @WithUserDetails(value = "admin_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canToggleCustomerStatus_andGetVehicles() throws Exception {
        Customer customer = new Customer();
        customer.setCustomerName("Status Target");
        customer.setPhone(uniquePhone());
        customer.setCustomerType(CustomerType.INDIVIDUAL);
        customer.setStatus(CustomerStatus.ACTIVE);
        Customer saved = customerRepository.save(customer);

        mockMvc.perform(patch("/api/v1/customers/" + saved.getId() + "/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCustomerStatusRequest(CustomerStatus.INACTIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("inactive"));

        mockMvc.perform(get("/api/v1/customers/" + saved.getId() + "/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/api/v1/customers/999999/vehicles"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Concurrent customer registrations with identical phone allow only one success")
    void concurrentDuplicatePhoneRegistration_handledSafely() throws Exception {
        String sharedPhone = uniquePhone();
        CustomUserDetails actor = new CustomUserDetails(staffUser);

        CreateCustomerRequest req = new CreateCustomerRequest(
                "Concurrent Customer",
                sharedPhone,
                null,
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                null,
                null,
                true,
                CustomerStatus.ACTIVE
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<String> task = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                CustomerDto dto = customerService.createCustomer(req, actor, null);
                return "CREATED:" + dto.id();
            } catch (ApiException ex) {
                if (ex.getStatus() == HttpStatus.CONFLICT) {
                    return "CONFLICT";
                }
                return "ERROR:" + ex.getStatus();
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

        long createdCount = results.stream().filter(r -> r.startsWith("CREATED:")).count();
        long conflictCount = results.stream().filter("CONFLICT"::equals).count();

        assertThat(createdCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(1);
    }

    @Test
    @DisplayName("CSRF protection rejects customer writes without CSRF token")
    @WithUserDetails(value = "staff_cust@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csrfProtection_rejectsMissingToken() throws Exception {
        CreateCustomerRequest req = new CreateCustomerRequest(
                "No CSRF",
                uniquePhone(),
                null,
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                null,
                null,
                true,
                CustomerStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }
}
