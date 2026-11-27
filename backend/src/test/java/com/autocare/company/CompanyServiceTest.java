package com.autocare.company;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.util.AdvisoryLockService;
import com.autocare.company.dto.CreateCompanyRequest;
import com.autocare.company.entity.PaymentTerms;
import com.autocare.company.mapper.CompanyMapper;
import com.autocare.company.repository.CustomerCreditAccountRepository;
import com.autocare.company.service.CompanyService;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.repository.VehicleRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CustomerCreditAccountRepository creditAccountRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private AdvisoryLockService advisoryLockService;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private HttpServletRequest httpRequest;

    private CompanyService companyService;
    private User adminUser;
    private User staffUser;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
        lenient().when(advisoryLockService.executeWithLocks(anyList(), any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());

        companyService = new CompanyService(
                customerRepository,
                creditAccountRepository,
                vehicleRepository,
                userRepository,
                new CompanyMapper(),
                auditService,
                advisoryLockService,
                transactionManager
        );

        adminUser = new User("Admin", "admin@autocare.local", "pw", UserRole.ADMIN, UserStatus.ACTIVE);
        adminUser.setId(1L);
        staffUser = new User("Staff", "staff@autocare.local", "pw", UserRole.STAFF, UserStatus.ACTIVE);
        staffUser.setId(2L);
    }

    @Test
    @DisplayName("Staff user cannot register company with non-zero credit limit (403 Forbidden)")
    void createCompany_staffWithCreditLimit_shouldThrowForbidden() {
        CreateCompanyRequest request = new CreateCompanyRequest(
                "Alpha Corp", "REG-1", null, "John", "0771112222",
                null, null, null, CustomerStatus.ACTIVE,
                new BigDecimal("50000.00"), PaymentTerms.DAYS_30, null
        );

        assertThatThrownBy(() -> companyService.createCompany(request, new CustomUserDetails(staffUser), httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        verifyNoInteractions(customerRepository, creditAccountRepository);
    }

    @Test
    @DisplayName("Custom payment terms without customDays are rejected with 400 Bad Request")
    void createCompany_customTermsWithoutDays_shouldThrowBadRequest() {
        CreateCompanyRequest request = new CreateCompanyRequest(
                "Beta Corp", null, null, "Jane", "0773334444",
                null, null, null, CustomerStatus.ACTIVE,
                BigDecimal.ZERO, PaymentTerms.CUSTOM, null
        );

        assertThatThrownBy(() -> companyService.createCompany(request, new CustomUserDetails(adminUser), httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    @DisplayName("Transaction rolls back when credit account persistence fails")
    void createCompany_creditAccountFailure_shouldRollbackTransaction() {
        CreateCompanyRequest request = new CreateCompanyRequest(
                "Rollback Corp", "REG-RB", null, "Bob", "0775556666",
                null, null, null, CustomerStatus.ACTIVE,
                new BigDecimal("10000.00"), PaymentTerms.DAYS_15, null
        );

        when(customerRepository.findFirstDuplicateCompany("Rollback Corp", "REG-RB")).thenReturn(Optional.empty());
        when(customerRepository.saveAndFlush(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(99L);
            return c;
        });
        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        when(creditAccountRepository.saveAndFlush(any())).thenThrow(new RuntimeException("Simulated DB failure"));

        assertThatThrownBy(() -> companyService.createCompany(request, new CustomUserDetails(adminUser), httpRequest))
                .isInstanceOf(RuntimeException.class);

        verify(transactionManager).rollback(any(TransactionStatus.class));
        verify(transactionManager, never()).commit(any());
    }
}
