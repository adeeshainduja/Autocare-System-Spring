package com.autocare.company.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.common.util.AdvisoryLockService;
import com.autocare.company.dto.CompanyDto;
import com.autocare.company.dto.CreateCompanyRequest;
import com.autocare.company.dto.CreditAccountDto;
import com.autocare.company.dto.UpdateCompanyRequest;
import com.autocare.company.dto.UpdateCreditAccountRequest;
import com.autocare.company.entity.CreditAccountStatus;
import com.autocare.company.entity.CustomerCreditAccount;
import com.autocare.company.entity.PaymentTerms;
import com.autocare.company.mapper.CompanyMapper;
import com.autocare.company.repository.CustomerCreditAccountRepository;
import com.autocare.customer.entity.Customer;
import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import com.autocare.customer.repository.CustomerRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.entity.UserRole;
import com.autocare.user.repository.UserRepository;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Business logic for Company Customer Management and Credit Account Configuration.
 * Stores companies in the shared customers table (customer_type = 'company')
 * and manages 1:1 CustomerCreditAccount records atomically.
 */
@Service
public class CompanyService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "companyName", "customerName", "registrationNumber", "status", "createdAt", "updatedAt"
    );

    private final CustomerRepository customerRepository;
    private final CustomerCreditAccountRepository creditAccountRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final CompanyMapper companyMapper;
    private final AuditService auditService;
    private final AdvisoryLockService advisoryLockService;
    private final TransactionTemplate transactionTemplate;

    public CompanyService(
            CustomerRepository customerRepository,
            CustomerCreditAccountRepository creditAccountRepository,
            VehicleRepository vehicleRepository,
            UserRepository userRepository,
            CompanyMapper companyMapper,
            AuditService auditService,
            AdvisoryLockService advisoryLockService,
            PlatformTransactionManager transactionManager
    ) {
        this.customerRepository = customerRepository;
        this.creditAccountRepository = creditAccountRepository;
        this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository;
        this.companyMapper = companyMapper;
        this.auditService = auditService;
        this.advisoryLockService = advisoryLockService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public Page<CompanyDto> listCompanies(
            String search,
            CustomerStatus status,
            Pageable pageable,
            CustomUserDetails currentUser
    ) {
        validateSortFields(pageable.getSort());
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Specification<Customer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("customerType"), CustomerType.COMPANY));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("companyName")), pattern),
                        cb.like(cb.lower(root.get("registrationNumber")), pattern),
                        cb.like(cb.lower(root.get("customerName")), pattern),
                        cb.like(cb.lower(root.get("phone")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                ));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Customer> page = customerRepository.findAll(spec, pageable);
        List<Long> companyIds = page.getContent().stream().map(Customer::getId).toList();
        Map<Long, Long> vehicleCounts = fetchVehicleCounts(companyIds);
        boolean includeCredit = isAdmin(currentUser);
        Map<Long, CustomerCreditAccount> creditAccounts = includeCredit ? fetchCreditAccounts(companyIds) : Map.of();

        return page.map(c -> companyMapper.toCompanyDto(
                c,
                vehicleCounts.getOrDefault(c.getId(), 0L),
                includeCredit ? creditAccounts.get(c.getId()) : null
        ));
    }

    @Transactional(readOnly = true)
    public CompanyDto getCompanyById(Long id, CustomUserDetails currentUser) {
        Customer company = findCompanyOrThrow(id);
        long vehicleCount = vehicleRepository.countByCustomerId(id);
        CustomerCreditAccount creditAccount = isAdmin(currentUser)
                ? creditAccountRepository.findByCustomerId(id).orElse(null)
                : null;
        return companyMapper.toCompanyDto(company, vehicleCount, creditAccount);
    }

    public CompanyDto createCompany(
            CreateCompanyRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String companyName = request.companyName().trim();
        String regNumber = normalizeOptional(request.registrationNumber());
        int termsDays = request.paymentTerms().resolveDays(request.customDays());

        BigDecimal requestedLimit = request.creditLimit() != null
                ? request.creditLimit().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (requestedLimit.compareTo(BigDecimal.ZERO) > 0 && !isAdmin(currentUser)) {
            throw new ApiException(
                    "Only administrators are authorized to configure a non-zero credit limit.",
                    HttpStatus.FORBIDDEN
            );
        }

        List<String> lockKeys = new ArrayList<>();
        lockKeys.add("company_name:" + companyName.toLowerCase(Locale.ROOT));
        if (regNumber != null) {
            lockKeys.add("company_reg:" + regNumber.toLowerCase(Locale.ROOT));
        }

        return advisoryLockService.executeWithLocks(lockKeys, () ->
                transactionTemplate.execute(txStatus -> {
                    Optional<Customer> duplicate = customerRepository.findFirstDuplicateCompany(companyName, regNumber);
                    if (duplicate.isPresent()) {
                        Customer existing = duplicate.get();
                        throw new ApiException(
                                String.format(
                                        "Company '%s' is already registered in the system (Company #%d).",
                                        existing.getCompanyName(), existing.getId()
                                ),
                                HttpStatus.CONFLICT
                        );
                    }

                    Customer company = new Customer();
                    company.setCustomerType(CustomerType.COMPANY);
                    company.setCompanyName(companyName);
                    company.setRegistrationNumber(regNumber);
                    company.setTaxNumber(normalizeOptional(request.taxNumber()));
                    company.setCustomerName(request.customerName().trim());
                    company.setPhone(request.phone().trim());
                    company.setEmail(normalizeOptional(request.email()));
                    company.setAddress(normalizeOptional(request.address()));
                    company.setNotes(normalizeOptional(request.notes()));
                    company.setSmsConsent(true);
                    company.setStatus(request.status());

                    Customer savedCompany = customerRepository.saveAndFlush(company);

                    User actor = resolveActor(currentUser);
                    CustomerCreditAccount creditAccount = new CustomerCreditAccount();
                    creditAccount.setCustomer(savedCompany);
                    creditAccount.setCreditLimit(requestedLimit);
                    creditAccount.setPaymentTermsDays(termsDays);
                    creditAccount.setOpeningBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    creditAccount.setStatus(
                            savedCompany.getStatus() == CustomerStatus.ACTIVE
                                    ? CreditAccountStatus.ACTIVE
                                    : CreditAccountStatus.SUSPENDED
                    );
                    creditAccount.setNotes("Account opened on registration. Payment terms: " + request.paymentTerms().getCode() + ".");
                    creditAccount.setCreatedBy(actor);

                    CustomerCreditAccount savedAccount = creditAccountRepository.saveAndFlush(creditAccount);

                    auditService.log(
                            actor,
                            "COMPANY_CREATED",
                            "Company & Credit",
                            String.format(
                                    "Registered company #%d (%s) with credit limit %s and %d-day terms.",
                                    savedCompany.getId(), savedCompany.getCompanyName(), requestedLimit, termsDays
                            ),
                            httpRequest
                    );

                    return companyMapper.toCompanyDto(savedCompany, 0L, savedAccount);
                })
        );
    }

    @Transactional
    public CompanyDto updateCompany(
            Long id,
            UpdateCompanyRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer company = findCompanyOrThrow(id);
        String companyName = request.companyName().trim();
        String regNumber = normalizeOptional(request.registrationNumber());

        Optional<Customer> duplicate = customerRepository.findFirstDuplicateCompanyExcludingId(
                companyName, regNumber, id
        );
        if (duplicate.isPresent()) {
            Customer other = duplicate.get();
            throw new ApiException(
                    String.format(
                            "Another company '%s' (#%d) already exists with this name or registration number.",
                            other.getCompanyName(), other.getId()
                    ),
                    HttpStatus.CONFLICT
            );
        }

        company.setCompanyName(companyName);
        company.setRegistrationNumber(regNumber);
        company.setTaxNumber(normalizeOptional(request.taxNumber()));
        company.setCustomerName(request.customerName().trim());
        company.setPhone(request.phone().trim());
        company.setEmail(normalizeOptional(request.email()));
        company.setAddress(normalizeOptional(request.address()));
        company.setNotes(normalizeOptional(request.notes()));
        company.setStatus(request.status());

        Customer updated = customerRepository.save(company);

        auditService.log(
                resolveActor(currentUser),
                "COMPANY_UPDATED",
                "Company & Credit",
                String.format("Updated company profile #%d (%s).", updated.getId(), updated.getCompanyName()),
                httpRequest
        );

        long vehicleCount = vehicleRepository.countByCustomerId(id);
        CustomerCreditAccount creditAccount = isAdmin(currentUser)
                ? creditAccountRepository.findByCustomerId(id).orElse(null)
                : null;
        return companyMapper.toCompanyDto(updated, vehicleCount, creditAccount);
    }

    @Transactional(readOnly = true)
    public CreditAccountDto getCreditAccount(Long companyId) {
        findCompanyOrThrow(companyId);
        CustomerCreditAccount account = creditAccountRepository.findByCustomerId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("CreditAccount", "companyId", companyId));
        return companyMapper.toCreditAccountDto(account);
    }

    /**
     * Idempotently initializes a default credit account for existing Section 4.1
     * company customers that were created before CustomerCreditAccount existed.
     */
    @Transactional
    public CreditAccountDto initializeCreditAccountIfMissing(
            Long companyId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer company = findCompanyOrThrow(companyId);
        Optional<CustomerCreditAccount> existing = creditAccountRepository.findByCustomerId(companyId);
        if (existing.isPresent()) {
            return companyMapper.toCreditAccountDto(existing.get());
        }

        User actor = resolveActor(currentUser);
        CustomerCreditAccount account = new CustomerCreditAccount();
        account.setCustomer(company);
        account.setCreditLimit(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        account.setPaymentTermsDays(30);
        account.setOpeningBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        account.setStatus(
                company.getStatus() == CustomerStatus.ACTIVE
                        ? CreditAccountStatus.ACTIVE
                        : CreditAccountStatus.SUSPENDED
        );
        account.setNotes("Initialized credit account for existing company profile.");
        account.setCreatedBy(actor);

        CustomerCreditAccount saved = creditAccountRepository.save(account);

        auditService.log(
                actor,
                "CREDIT_ACCOUNT_INITIALIZED",
                "Company & Credit",
                String.format("Initialized default credit account for company #%d (%s).",
                        company.getId(), company.getCompanyName()),
                httpRequest
        );

        return companyMapper.toCreditAccountDto(saved);
    }

    @Transactional
    public CreditAccountDto updateCreditAccount(
            Long companyId,
            UpdateCreditAccountRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Customer company = findCompanyOrThrow(companyId);
        int termsDays = request.paymentTerms().resolveDays(request.customDays());
        BigDecimal newLimit = request.creditLimit().setScale(2, RoundingMode.HALF_UP);
        User actor = resolveActor(currentUser);

        CustomerCreditAccount account = creditAccountRepository.findByCustomerId(companyId)
                .orElseGet(() -> {
                    CustomerCreditAccount created = new CustomerCreditAccount();
                    created.setCustomer(company);
                    created.setOpeningBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    created.setCreatedBy(actor);
                    return created;
                });

        account.setCreditLimit(newLimit);
        account.setPaymentTermsDays(termsDays);
        account.setStatus(request.status());
        account.setNotes(normalizeOptional(request.notes()));

        CustomerCreditAccount saved = creditAccountRepository.save(account);

        auditService.log(
                actor,
                "CREDIT_ACCOUNT_UPDATED",
                "Company & Credit",
                String.format(
                        "Updated credit configuration for company #%d (%s): limit=%s, terms=%d days, status=%s.",
                        company.getId(), company.getCompanyName(), newLimit, termsDays, saved.getStatus().getValue()
                ),
                httpRequest
        );

        return companyMapper.toCreditAccountDto(saved);
    }

    private Customer findCompanyOrThrow(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", id));
        if (customer.getCustomerType() != CustomerType.COMPANY) {
            throw new ResourceNotFoundException("Company", "id", id);
        }
        return customer;
    }

    private Map<Long, Long> fetchVehicleCounts(List<Long> companyIds) {
        if (companyIds == null || companyIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : vehicleRepository.countVehiclesByCustomerIds(companyIds)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    private Map<Long, CustomerCreditAccount> fetchCreditAccounts(List<Long> companyIds) {
        if (companyIds == null || companyIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, CustomerCreditAccount> map = new HashMap<>();
        for (CustomerCreditAccount account : creditAccountRepository.findByCustomerIdIn(companyIds)) {
            map.put(account.getCustomer().getId(), account);
        }
        return map;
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

    private boolean isAdmin(CustomUserDetails user) {
        return user != null && user.getRole() == UserRole.ADMIN;
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }

    private String normalizeOptional(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
