package com.autocare.customer.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.customer.dto.CreateCustomerRequest;
import com.autocare.customer.dto.CustomerDto;
import com.autocare.customer.dto.UpdateCustomerRequest;
import com.autocare.customer.dto.UpdateCustomerStatusRequest;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.mapper.CustomerMapper;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import com.autocare.vehicle.dto.VehicleDto;
import com.autocare.vehicle.mapper.VehicleMapper;
import com.autocare.vehicle.repository.VehicleRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Business logic for Customer Management (Individual & Company profiles).
 * Preserves Laravel duplicate-phone detection and audit logging without adding
 * premature unique constraints that would break legacy data compatibility.
 */
@Service
public class CustomerService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "customerName", "companyName", "customerType", "status", "createdAt", "updatedAt"
    );

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final VehicleRepository vehicleRepository;
    private final VehicleMapper vehicleMapper;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    /**
     * Striped per-phone lock to prevent concurrent duplicate registrations with the
     * same phone number when no database unique constraint exists.
     */
    private final ConcurrentHashMap<String, Object> phoneLocks = new ConcurrentHashMap<>();

    public CustomerService(
            CustomerRepository customerRepository,
            CustomerMapper customerMapper,
            VehicleRepository vehicleRepository,
            VehicleMapper vehicleMapper,
            UserRepository userRepository,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.customerRepository = customerRepository;
        this.customerMapper = customerMapper;
        this.vehicleRepository = vehicleRepository;
        this.vehicleMapper = vehicleMapper;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public Page<CustomerDto> listCustomers(
            String search,
            CustomerType customerType,
            CustomerStatus status,
            Pageable pageable
    ) {
        validateSortFields(pageable.getSort());

        Specification<Customer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate nameLike = cb.like(cb.lower(root.get("customerName")), pattern);
                Predicate phoneLike = cb.like(cb.lower(root.get("phone")), pattern);
                Predicate emailLike = cb.like(cb.lower(root.get("email")), pattern);
                Predicate companyLike = cb.like(cb.lower(root.get("companyName")), pattern);
                predicates.add(cb.or(nameLike, phoneLike, emailLike, companyLike));
            }

            if (customerType != null) {
                predicates.add(cb.equal(root.get("customerType"), customerType));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Customer> customerPage = customerRepository.findAll(spec, pageable);
        List<Long> customerIds = customerPage.getContent().stream().map(Customer::getId).toList();
        Map<Long, Long> vehicleCounts = fetchVehicleCounts(customerIds);

        return customerPage.map(customer ->
                customerMapper.toDto(customer, vehicleCounts.getOrDefault(customer.getId(), 0L))
        );
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomerById(Long id) {
        Customer customer = findCustomerOrThrow(id);
        long vehicleCount = vehicleRepository.countByCustomerId(id);
        return customerMapper.toDto(customer, vehicleCount);
    }

    @Transactional(readOnly = true)
    public List<VehicleDto> getCustomerVehicles(Long id) {
        findCustomerOrThrow(id);
        return vehicleRepository.findByCustomerIdWithDetailsOrderByIdDesc(id)
                .stream()
                .map(vehicleMapper::toDto)
                .toList();
    }

    public CustomerDto createCustomer(
            CreateCustomerRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CustomerType effectiveType = request.customerType() != null
                ? request.customerType()
                : CustomerType.INDIVIDUAL;

        validateCompanyRequirement(effectiveType, request.companyName());

        String normalizedPhone = request.phone().trim();
        Object lock = phoneLocks.computeIfAbsent(normalizedPhone, k -> new Object());

        try {
            synchronized (lock) {
                return transactionTemplate.execute(status -> {
                    Optional<Customer> existing = customerRepository.findFirstByPhone(normalizedPhone);
                    if (existing.isPresent()) {
                        Customer found = existing.get();
                        throw new ApiException(
                                String.format(
                                        "Customer '%s' already exists with this phone number (Customer #%d). Please link vehicles to the existing profile.",
                                        found.getCustomerName(), found.getId()
                                ),
                                HttpStatus.CONFLICT
                        );
                    }

                    Customer entity = customerMapper.toEntity(request);
                    Customer saved = customerRepository.save(entity);

                    auditService.log(
                            resolveActor(currentUser),
                            "CUSTOMER_CREATED",
                            "Customers",
                            String.format("Registered new %s customer #%d (%s).",
                                    saved.getCustomerType().getValue(),
                                    saved.getId(),
                                    saved.getCustomerName()),
                            httpRequest
                    );

                    return customerMapper.toDto(saved, 0L);
                });
            }
        } finally {
            phoneLocks.remove(normalizedPhone, lock);
        }
    }

    @Transactional
    public CustomerDto updateCustomer(
            Long id,
            UpdateCustomerRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer existing = findCustomerOrThrow(id);

        CustomerType effectiveType = request.customerType() != null
                ? request.customerType()
                : existing.getCustomerType();
        validateCompanyRequirement(effectiveType, request.companyName());

        String newPhone = request.phone().trim();
        Optional<Customer> phoneCollision = customerRepository.findFirstByPhoneAndIdNot(newPhone, id);
        if (phoneCollision.isPresent()) {
            Customer other = phoneCollision.get();
            throw new ApiException(
                    String.format(
                            "Another customer '%s' (#%d) is already registered with this phone number.",
                            other.getCustomerName(), other.getId()
                    ),
                    HttpStatus.CONFLICT
            );
        }

        customerMapper.updateEntity(existing, request);
        Customer updated = customerRepository.save(existing);

        auditService.log(
                resolveActor(currentUser),
                "CUSTOMER_UPDATED",
                "Customers",
                String.format("Updated %s customer #%d (%s).",
                        updated.getCustomerType().getValue(),
                        updated.getId(),
                        updated.getCustomerName()),
                httpRequest
        );

        return customerMapper.toDto(updated, vehicleRepository.countByCustomerId(id));
    }

    @Transactional
    public CustomerDto updateCustomerStatus(
            Long id,
            UpdateCustomerStatusRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer existing = findCustomerOrThrow(id);

        CustomerStatus targetStatus = (request != null && request.status() != null)
                ? request.status()
                : (existing.getStatus() == CustomerStatus.ACTIVE ? CustomerStatus.INACTIVE : CustomerStatus.ACTIVE);

        existing.setStatus(targetStatus);
        Customer updated = customerRepository.save(existing);

        auditService.log(
                resolveActor(currentUser),
                "CUSTOMER_STATUS_CHANGED",
                "Customers",
                String.format("Changed status for customer #%d (%s) to %s.",
                        updated.getId(), updated.getCustomerName(), targetStatus.getValue()),
                httpRequest
        );

        return customerMapper.toDto(updated, vehicleRepository.countByCustomerId(id));
    }

    private Map<Long, Long> fetchVehicleCounts(List<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : vehicleRepository.countVehiclesByCustomerIds(customerIds)) {
            Long custId = ((Number) row[0]).longValue();
            Long count = ((Number) row[1]).longValue();
            counts.put(custId, count);
        }
        return counts;
    }

    private void validateCompanyRequirement(CustomerType type, String companyName) {
        if (type == CustomerType.COMPANY && (companyName == null || companyName.isBlank())) {
            throw new ApiException("Company Name is required when customer type is Company.", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateSortFields(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return;
        }
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(
                        String.format("Sorting by '%s' is not supported.", order.getProperty()),
                        HttpStatus.BAD_REQUEST
                );
            }
        }
    }

    private Customer findCustomerOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", "id", id));
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }
}
