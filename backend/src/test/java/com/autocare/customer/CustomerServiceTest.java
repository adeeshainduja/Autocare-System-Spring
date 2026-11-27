package com.autocare.customer;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.customer.dto.CreateCustomerRequest;
import com.autocare.customer.dto.CustomerDto;
import com.autocare.customer.dto.UpdateCustomerStatusRequest;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.mapper.CustomerMapper;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.customer.service.CustomerService;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.entity.UserStatus;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.mapper.VehicleMapper;
import com.autocare.vehicle.repository.VehicleRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private HttpServletRequest httpRequest;

    @Mock
    private PlatformTransactionManager transactionManager;

    private CustomerMapper customerMapper;
    private CustomerService customerService;
    private User staffUser;
    private CustomUserDetails staffDetails;

    @BeforeEach
    void setUp() {
        customerMapper = new CustomerMapper();
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());

        customerService = new CustomerService(
                customerRepository,
                customerMapper,
                vehicleRepository,
                new VehicleMapper(),
                userRepository,
                auditService,
                transactionManager
        );

        staffUser = new User("Staff", "staff@autocare.local", "pw", UserRole.STAFF, UserStatus.ACTIVE);
        staffUser.setId(2L);
        staffDetails = new CustomUserDetails(staffUser);
    }

    @Test
    @DisplayName("createCustomer registers individual customer and records audit log")
    void createCustomer_individual_shouldSucceedAndAudit() {
        CreateCustomerRequest request = new CreateCustomerRequest(
                "  Kasun Perera  ",
                "  0771234567  ",
                "kasun@example.com",
                CustomerType.INDIVIDUAL,
                null,
                null,
                null,
                "124 Galle Road",
                "VIP",
                true,
                CustomerStatus.ACTIVE
        );

        when(customerRepository.findFirstByPhone("0771234567")).thenReturn(Optional.empty());
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer saved = inv.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        CustomerDto result = customerService.createCustomer(request, staffDetails, httpRequest);

        assertThat(result.id()).isEqualTo(100L);
        assertThat(result.customerName()).isEqualTo("Kasun Perera");
        assertThat(result.phone()).isEqualTo("0771234567");
        assertThat(result.customerType()).isEqualTo(CustomerType.INDIVIDUAL);
        assertThat(result.status()).isEqualTo(CustomerStatus.ACTIVE);

        verify(auditService).log(
                eq(staffUser),
                eq("CUSTOMER_CREATED"),
                eq("Customers"),
                contains("#100"),
                eq(httpRequest)
        );
    }

    @Test
    @DisplayName("createCustomer rejects company customer when companyName is missing")
    void createCustomer_companyWithoutName_shouldThrowBadRequest() {
        CreateCustomerRequest request = new CreateCustomerRequest(
                "Nimal Silva",
                "0779998888",
                null,
                CustomerType.COMPANY,
                "   ",
                null,
                null,
                null,
                null,
                true,
                CustomerStatus.ACTIVE
        );

        assertThatThrownBy(() -> customerService.createCustomer(request, staffDetails, httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(customerRepository);
    }

    @Test
    @DisplayName("createCustomer rejects duplicate phone with 409 Conflict")
    void createCustomer_duplicatePhone_shouldThrowConflict() {
        Customer existing = new Customer();
        existing.setId(44L);
        existing.setCustomerName("Existing Owner");
        existing.setPhone("0771112222");

        CreateCustomerRequest request = new CreateCustomerRequest(
                "Duplicate Owner",
                "0771112222",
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

        when(customerRepository.findFirstByPhone("0771112222")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> customerService.createCustomer(request, staffDetails, httpRequest))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(customerRepository, never()).save(any());
    }

    @Test
    @DisplayName("listCustomers rejects unsupported sort property")
    void listCustomers_invalidSort_shouldThrowBadRequest() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("password"));

        assertThatThrownBy(() -> customerService.listCustomers(null, null, null, pageable))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    @DisplayName("updateCustomerStatus updates status and records audit log")
    void updateCustomerStatus_shouldPersistAndAudit() {
        Customer customer = new Customer();
        customer.setId(15L);
        customer.setCustomerName("Amal");
        customer.setStatus(CustomerStatus.ACTIVE);

        when(customerRepository.findById(15L)).thenReturn(Optional.of(customer));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomerDto updated = customerService.updateCustomerStatus(
                15L,
                new UpdateCustomerStatusRequest(CustomerStatus.INACTIVE),
                staffDetails,
                httpRequest
        );

        assertThat(updated.status()).isEqualTo(CustomerStatus.INACTIVE);
        verify(auditService).log(
                eq(staffUser),
                eq("CUSTOMER_STATUS_CHANGED"),
                eq("Customers"),
                contains("inactive"),
                eq(httpRequest)
        );
    }
}
