package com.autocare.company;

import com.autocare.audit.entity.ActivityLog;
import com.autocare.audit.repository.ActivityLogRepository;
import com.autocare.branch.entity.Branch;
import com.autocare.branch.repository.BranchRepository;
import com.autocare.common.exception.ApiException;
import com.autocare.company.dto.CompanyDto;
import com.autocare.company.dto.CreateCompanyRequest;
import com.autocare.company.dto.UpdateCreditAccountRequest;
import com.autocare.company.entity.CreditAccountStatus;
import com.autocare.company.entity.PaymentTerms;
import com.autocare.company.repository.CustomerCreditAccountRepository;
import com.autocare.company.service.CompanyService;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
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

import java.math.BigDecimal;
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
class CompanyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CompanyService companyService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerCreditAccountRepository creditAccountRepository;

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
                        new Branch("BR-COMP-TEST", "Company Test Branch", "Colombo", "111", "comp@test.local", true, true)
                ));

        adminUser = userRepository.findByEmail("admin_comp@autocare.local").orElseGet(() -> {
            User u = new User("Company Admin", "admin_comp@autocare.local", passwordEncoder.encode("Password123!"), UserRole.ADMIN, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });

        staffUser = userRepository.findByEmail("staff_comp@autocare.local").orElseGet(() -> {
            User u = new User("Company Staff", "staff_comp@autocare.local", passwordEncoder.encode("Password123!"), UserRole.STAFF, UserStatus.ACTIVE);
            u.getBranches().add(branch);
            return userRepository.save(u);
        });
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Test
    @DisplayName("Unauthenticated requests to company endpoints return 401")
    void unauthenticated_cannotAccessCompanies() throws Exception {
        mockMvc.perform(get("/api/v1/companies"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/companies")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Admin registers company with credit account, audit log recorded, and duplicates rejected")
    @WithUserDetails(value = "admin_comp@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canCreateCompanyWithCreditAccount_andDuplicatesRejected() throws Exception {
        String suffix = uniqueSuffix();
        String companyName = "Apex Fleet " + suffix;
        String regNumber = "PV-" + suffix;

        CreateCompanyRequest request = new CreateCompanyRequest(
                companyName,
                regNumber,
                "TIN-" + suffix,
                "Ruwan Fernando",
                "0771002000",
                "fleet@apex.lk",
                "Colombo 05",
                "Key corporate client",
                CustomerStatus.ACTIVE,
                new BigDecimal("250000.50"),
                PaymentTerms.DAYS_30,
                null
        );

        mockMvc.perform(post("/api/v1/companies")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyName").value(companyName))
                .andExpect(jsonPath("$.data.creditAccount.creditLimit").value(250000.50))
                .andExpect(jsonPath("$.data.creditAccount.openingBalance").value(0.00))
                .andExpect(jsonPath("$.data.creditAccount.paymentTermsDays").value(30))
                .andExpect(jsonPath("$.data.creditAccount.status").value("active"));

        List<ActivityLog> logs = activityLogRepository
                .findByUserIdOrderByCreatedAtDesc(adminUser.getId(), PageRequest.of(0, 10))
                .getContent();
        assertThat(logs).anySatisfy(log -> {
            assertThat(log.getAction()).isEqualTo("COMPANY_CREATED");
            assertThat(log.getDescription()).contains(companyName);
        });

        // Case-insensitive duplicate company name rejected with 409 Conflict
        CreateCompanyRequest dupName = new CreateCompanyRequest(
                companyName.toLowerCase(), null, null, "Someone", "0779990000",
                null, null, null, CustomerStatus.ACTIVE, BigDecimal.ZERO, PaymentTerms.IMMEDIATE, null
        );
        mockMvc.perform(post("/api/v1/companies")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupName)))
                .andExpect(status().isConflict());

        // Duplicate registration number rejected with 409 Conflict
        CreateCompanyRequest dupReg = new CreateCompanyRequest(
                "Completely Different " + suffix, regNumber, null, "Someone", "0779990001",
                null, null, null, CustomerStatus.ACTIVE, BigDecimal.ZERO, PaymentTerms.IMMEDIATE, null
        );
        mockMvc.perform(post("/api/v1/companies")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupReg)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Staff cannot set non-zero credit limit or modify credit account, and PUT ignores credit fields")
    @WithUserDetails(value = "staff_comp@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void staff_financialSecurityEnforcement() throws Exception {
        String suffix = uniqueSuffix();
        CreateCompanyRequest staffWithLimit = new CreateCompanyRequest(
                "Unauthorized Limit Co " + suffix, null, null, "Contact", "0774445555",
                null, null, null, CustomerStatus.ACTIVE,
                new BigDecimal("10000.00"), PaymentTerms.DAYS_7, null
        );

        mockMvc.perform(post("/api/v1/companies")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staffWithLimit)))
                .andExpect(status().isForbidden());

        // Create as Admin with 50,000 limit
        CompanyDto created = companyService.createCompany(
                new CreateCompanyRequest(
                        "Protected Co " + suffix, "REG-P-" + suffix, null, "Contact", "0774445556",
                        null, null, null, CustomerStatus.ACTIVE,
                        new BigDecimal("50000.00"), PaymentTerms.DAYS_15, null
                ),
                new CustomUserDetails(adminUser),
                null
        );

        // Staff attempts PATCH credit account -> 403 Forbidden
        UpdateCreditAccountRequest creditPatch = new UpdateCreditAccountRequest(
                new BigDecimal("999999.00"), PaymentTerms.DAYS_30, null, CreditAccountStatus.ACTIVE, "Tamper"
        );
        mockMvc.perform(patch("/api/v1/companies/" + created.id() + "/credit-account")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(creditPatch)))
                .andExpect(status().isForbidden());

        // Staff cannot view sensitive credit account endpoint directly -> 403 Forbidden
        mockMvc.perform(get("/api/v1/companies/" + created.id() + "/credit-account"))
                .andExpect(status().isForbidden());

        // Staff updates general profile with injected creditLimit -> creditAccount redacted for staff & limit untouched
        Map<String, Object> profileUpdate = Map.of(
                "companyName", "Protected Co Updated " + suffix,
                "registrationNumber", "REG-P-" + suffix,
                "customerName", "Updated Contact",
                "phone", "0774445556",
                "status", "active",
                "creditLimit", 999999.00
        );
        mockMvc.perform(put("/api/v1/companies/" + created.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("Protected Co Updated " + suffix))
                .andExpect(jsonPath("$.data.creditAccount").doesNotExist());

        // Verify as Admin that the creditLimit remained 50,000.00
        CompanyDto adminView = companyService.getCompanyById(created.id(), new CustomUserDetails(adminUser));
        assertThat(adminView.creditAccount().creditLimit()).isEqualByComparingTo("50000.00");
    }

    @Test
    @DisplayName("Admin updates credit account with BigDecimal, custom terms, and audit log")
    @WithUserDetails(value = "admin_comp@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void admin_canUpdateCreditAccountAndInitializeMissing() throws Exception {
        String suffix = uniqueSuffix();
        // Simulate legacy Section 4.1 company without credit account
        Customer legacyCompany = new Customer();
        legacyCompany.setCustomerType(CustomerType.COMPANY);
        legacyCompany.setCompanyName("Legacy Co " + suffix);
        legacyCompany.setCustomerName("Legacy Contact");
        legacyCompany.setPhone("0778887777");
        legacyCompany.setStatus(CustomerStatus.ACTIVE);
        legacyCompany = customerRepository.save(legacyCompany);

        // Idempotent initialization
        mockMvc.perform(post("/api/v1/companies/" + legacyCompany.getId() + "/credit-account")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditLimit").value(0.00))
                .andExpect(jsonPath("$.data.paymentTermsDays").value(30));

        // Calling again does not create duplicate
        mockMvc.perform(post("/api/v1/companies/" + legacyCompany.getId() + "/credit-account")
                        .with(csrf()))
                .andExpect(status().isOk());
        assertThat(creditAccountRepository.findByCustomerId(legacyCompany.getId())).isPresent();

        // Update credit configuration with custom 45-day terms
        UpdateCreditAccountRequest updateReq = new UpdateCreditAccountRequest(
                new BigDecimal("175000.75"),
                PaymentTerms.CUSTOM,
                45,
                CreditAccountStatus.SUSPENDED,
                "Temporarily suspended pending review"
        );

        mockMvc.perform(patch("/api/v1/companies/" + legacyCompany.getId() + "/credit-account")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditLimit").value(175000.75))
                .andExpect(jsonPath("$.data.paymentTermsDays").value(45))
                .andExpect(jsonPath("$.data.paymentTermsCode").value("custom"))
                .andExpect(jsonPath("$.data.status").value("suspended"));

        // Negative credit limit rejected with 400 Bad Request
        UpdateCreditAccountRequest negativeReq = new UpdateCreditAccountRequest(
                new BigDecimal("-10.00"), PaymentTerms.DAYS_30, null, CreditAccountStatus.ACTIVE, null
        );
        mockMvc.perform(patch("/api/v1/companies/" + legacyCompany.getId() + "/credit-account")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negativeReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("creditLimit")));
    }

    @Test
    @DisplayName("Concurrent duplicate company registrations are serialized safely via MySQL advisory lock")
    void concurrentDuplicateCompanyRegistration_handledSafely() throws Exception {
        String suffix = uniqueSuffix();
        String companyName = "Concurrent Fleet " + suffix;
        CustomUserDetails actor = new CustomUserDetails(adminUser);

        CreateCompanyRequest req = new CreateCompanyRequest(
                companyName, "REG-CONC-" + suffix, null, "Owner", "0772223334",
                null, null, null, CustomerStatus.ACTIVE, BigDecimal.ZERO, PaymentTerms.DAYS_30, null
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<String> task = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                CompanyDto dto = companyService.createCompany(req, actor, null);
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
    @DisplayName("CSRF protection rejects company writes without CSRF token")
    @WithUserDetails(value = "admin_comp@autocare.local", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void csrfProtection_rejectsMissingToken() throws Exception {
        mockMvc.perform(post("/api/v1/companies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
