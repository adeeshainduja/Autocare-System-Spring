package com.autocare.inventory.supplier.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.supplier.dto.CreateSupplierRequest;
import com.autocare.inventory.supplier.dto.SupplierDto;
import com.autocare.inventory.supplier.dto.SupplierLookupDto;
import com.autocare.inventory.supplier.dto.UpdateSupplierRequest;
import com.autocare.inventory.supplier.dto.UpdateSupplierStatusRequest;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.supplier.repository.SupplierRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Business logic for global Inventory Supplier Management (Phase 5.1).
 */
@Service
public class SupplierService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int LOOKUP_LIMIT = 500;
    private static final int EXPORT_BATCH_SIZE = 200;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "registrationNumber", "active", "createdAt", "updatedAt"
    );
    private static final DateTimeFormatter CSV_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SupplierService(
            SupplierRepository supplierRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.supplierRepository = supplierRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<SupplierDto> listSuppliers(String search, String status, Pageable pageable) {
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Pageable boundedPageable = sanitizePageable(pageable);
        Specification<Supplier> spec = buildSpec(search, status);
        return supplierRepository.findAll(spec, boundedPageable).map(SupplierDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public List<SupplierLookupDto> lookupSuppliers(boolean activeOnly) {
        Pageable limit = PageRequest.of(0, LOOKUP_LIMIT, Sort.by("name").ascending());
        List<Supplier> rows = activeOnly
                ? supplierRepository.findByActiveTrueOrderByNameAsc(limit)
                : supplierRepository.findAllByOrderByNameAsc(limit);
        return rows.stream().map(SupplierLookupDto::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public SupplierDto getSupplierById(Long id) {
        return SupplierDto.fromEntity(findOrThrow(id));
    }

    @Transactional
    public SupplierDto createSupplier(
            CreateSupplierRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String name = request.name().trim();
        if (supplierRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException("A supplier with this name already exists.", HttpStatus.CONFLICT);
        }

        Supplier supplier = new Supplier();
        supplier.setName(name);
        supplier.setRegistrationNumber(normalizeOptional(request.registrationNumber()));
        supplier.setAddress(normalizeOptional(request.address()));
        supplier.setMobile(normalizeOptional(request.mobile()));
        supplier.setFax(normalizeOptional(request.fax()));
        supplier.setOfficePhone(normalizeOptional(request.officePhone()));
        supplier.setActive(request.isActive() == null || request.isActive());

        Supplier saved;
        try {
            saved = supplierRepository.saveAndFlush(supplier);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("A supplier with this name already exists.", HttpStatus.CONFLICT);
        }

        auditService.log(
                resolveActor(currentUser),
                "SUPPLIER_CREATED",
                "Suppliers",
                String.format("Registered supplier #%d (%s).", saved.getId(), saved.getName()),
                httpRequest
        );

        return SupplierDto.fromEntity(saved);
    }

    @Transactional
    public SupplierDto updateSupplier(
            Long id,
            UpdateSupplierRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Supplier existing = findOrThrow(id);

        if (!existing.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Supplier record was modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        String name = request.name().trim();
        if (supplierRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ApiException("A supplier with this name already exists.", HttpStatus.CONFLICT);
        }

        existing.setName(name);
        existing.setRegistrationNumber(normalizeOptional(request.registrationNumber()));
        existing.setAddress(normalizeOptional(request.address()));
        existing.setMobile(normalizeOptional(request.mobile()));
        existing.setFax(normalizeOptional(request.fax()));
        existing.setOfficePhone(normalizeOptional(request.officePhone()));
        if (request.isActive() != null) {
            existing.setActive(request.isActive());
        }

        Supplier updated;
        try {
            updated = supplierRepository.saveAndFlush(existing);
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Supplier record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("A supplier with this name already exists.", HttpStatus.CONFLICT);
        }

        auditService.log(
                resolveActor(currentUser),
                "SUPPLIER_UPDATED",
                "Suppliers",
                String.format("Updated supplier #%d (%s).", updated.getId(), updated.getName()),
                httpRequest
        );

        return SupplierDto.fromEntity(updated);
    }

    @Transactional
    public SupplierDto updateSupplierStatus(
            Long id,
            UpdateSupplierStatusRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Supplier existing = findOrThrow(id);

        if (!existing.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Supplier record was modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        boolean nextActive = Boolean.TRUE.equals(request.isActive());
        existing.setActive(nextActive);

        Supplier updated;
        try {
            updated = supplierRepository.saveAndFlush(existing);
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Supplier record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        auditService.log(
                resolveActor(currentUser),
                "SUPPLIER_STATUS_CHANGED",
                "Suppliers",
                String.format("Changed supplier #%d (%s) status to %s.",
                        updated.getId(), updated.getName(), nextActive ? "active" : "inactive"),
                httpRequest
        );

        return SupplierDto.fromEntity(updated);
    }

    @Transactional
    public void deleteSupplier(Long id, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        Supplier existing = findOrThrow(id);
        String supplierName = existing.getName();

        try {
            supplierRepository.delete(existing);
            supplierRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    String.format(
                            "Cannot delete supplier '%s' because purchase/GRN or stock transactions exist. You may deactivate the supplier instead.",
                            supplierName
                    ),
                    HttpStatus.CONFLICT
            );
        }

        auditService.log(
                resolveActor(currentUser),
                "SUPPLIER_DELETED",
                "Suppliers",
                String.format("Deleted supplier #%d (%s).", id, supplierName),
                httpRequest
        );
    }

    @Transactional(readOnly = true)
    public void exportSuppliersCsv(String search, String status, OutputStream outputStream) throws IOException {
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }
        Specification<Supplier> spec = buildSpec(search, status);

        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        // UTF-8 BOM for Excel compatibility
        writer.write('\uFEFF');
        writer.write("Supplier Name,Registration No,Mobile,Office Phone,Fax,Address,Status,Created At\r\n");

        int pageNum = 0;
        Page<Supplier> batch;
        do {
            Pageable pageable = PageRequest.of(pageNum, EXPORT_BATCH_SIZE, Sort.by("name").ascending().and(Sort.by("id").ascending()));
            batch = supplierRepository.findAll(spec, pageable);
            for (Supplier s : batch.getContent()) {
                writer.write(formatCsvRow(
                        s.getName(),
                        s.getRegistrationNumber(),
                        s.getMobile(),
                        s.getOfficePhone(),
                        s.getFax(),
                        s.getAddress(),
                        s.isActive() ? "Active" : "Inactive",
                        s.getCreatedAt() != null ? CSV_DATE_FORMAT.format(s.getCreatedAt()) : ""
                ));
            }
            pageNum++;
        } while (batch.hasNext());

        writer.flush();
    }

    private Specification<Supplier> buildSpec(String search, String status) {
        Boolean activeFilter = parseStatusFilter(status);

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("mobile")), pattern),
                        cb.like(cb.lower(root.get("registrationNumber")), pattern),
                        cb.like(cb.lower(root.get("officePhone")), pattern),
                        cb.like(cb.lower(root.get("address")), pattern)
                ));
            }

            if (activeFilter != null) {
                predicates.add(cb.equal(root.get("active"), activeFilter));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Boolean parseStatusFilter(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toLowerCase();
        if ("active".equals(normalized) || "true".equals(normalized)) {
            return Boolean.TRUE;
        }
        if ("inactive".equals(normalized) || "false".equals(normalized)) {
            return Boolean.FALSE;
        }
        throw new ApiException("Supplier status filter must be 'active' or 'inactive'.", HttpStatus.BAD_REQUEST);
    }

    private Pageable sanitizePageable(Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), MAX_PAGE_SIZE);
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            return PageRequest.of(pageable.getPageNumber(), size, Sort.by("name").ascending().and(Sort.by("id").ascending()));
        }

        List<Sort.Order> safeOrders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String property = "isActive".equals(order.getProperty()) ? "active" : order.getProperty();
            if (!ALLOWED_SORT_FIELDS.contains(property)) {
                throw new ApiException(
                        String.format("Sorting by '%s' is not supported.", order.getProperty()),
                        HttpStatus.BAD_REQUEST
                );
            }
            safeOrders.add(new Sort.Order(order.getDirection(), property));
        }
        return PageRequest.of(pageable.getPageNumber(), size, Sort.by(safeOrders));
    }

    String formatCsvRow(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCsvCell(fields[i]));
        }
        sb.append("\r\n");
        return sb.toString();
    }

    /**
     * Escapes a CSV cell and neutralizes spreadsheet formula injection (=, +, -, @, tab, CR).
     */
    String escapeCsvCell(String rawValue) {
        String value = rawValue == null ? "" : rawValue;
        String safe = value;
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            String trimmedLeading = value.stripLeading();
            char firstNonSpace = trimmedLeading.isEmpty() ? '\0' : trimmedLeading.charAt(0);
            if (isFormulaTrigger(first) || isFormulaTrigger(firstNonSpace)) {
                safe = "'" + value;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private boolean isFormulaTrigger(char c) {
        return c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r';
    }

    private Supplier findOrThrow(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", "id", id));
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
