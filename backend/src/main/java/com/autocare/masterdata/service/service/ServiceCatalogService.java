package com.autocare.masterdata.service.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.service.dto.CreateServiceRequest;
import com.autocare.masterdata.service.dto.ServiceDto;
import com.autocare.masterdata.service.dto.UpdateServiceRequest;
import com.autocare.masterdata.service.dto.UpdateServiceStatusRequest;
import com.autocare.masterdata.service.entity.ServiceStatus;
import com.autocare.masterdata.service.entity.WorkshopService;
import com.autocare.masterdata.service.mapper.ServiceMapper;
import com.autocare.masterdata.service.repository.ServiceRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Business logic for global Master Data Service Management.
 * Replicates AutoCare Laravel service catalog behavior with Spring Security RBAC and audit logging.
 */
@Service
public class ServiceCatalogService {

    private final ServiceRepository serviceRepository;
    private final ServiceMapper serviceMapper;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ServiceCatalogService(
            ServiceRepository serviceRepository,
            ServiceMapper serviceMapper,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.serviceRepository = serviceRepository;
        this.serviceMapper = serviceMapper;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<ServiceDto> listServices(String search, ServiceStatus status, Pageable pageable) {
        Specification<WorkshopService> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate codeLike = cb.like(cb.lower(root.get("code")), pattern);
                Predicate nameLike = cb.like(cb.lower(root.get("name")), pattern);
                Predicate descriptionLike = cb.like(cb.lower(root.get("description")), pattern);
                predicates.add(cb.or(codeLike, nameLike, descriptionLike));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return serviceRepository.findAll(spec, pageable).map(serviceMapper::toDto);
    }

    @Transactional(readOnly = true)
    public ServiceDto getServiceById(Long id) {
        WorkshopService service = findServiceOrThrow(id);
        return serviceMapper.toDto(service);
    }

    @Transactional(readOnly = true)
    public String suggestNextCode() {
        long nextNumber = serviceRepository.count() + 1;
        String candidate = formatServiceCode(nextNumber);
        while (serviceRepository.existsByCodeIgnoreCase(candidate)) {
            nextNumber++;
            candidate = formatServiceCode(nextNumber);
        }
        return candidate;
    }

    @Transactional
    public ServiceDto createService(
            CreateServiceRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String normalizedCode = request.code().trim();
        if (serviceRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ApiException(
                    "This service code has already been registered. Please use a unique code.",
                    HttpStatus.CONFLICT
            );
        }

        WorkshopService entity = serviceMapper.toEntity(request);
        WorkshopService saved = serviceRepository.save(entity);

        auditService.log(
                resolveActor(currentUser),
                "SERVICE_CREATED",
                "Services",
                String.format("Added new service: %s (%s) with status %s.",
                        saved.getName(), saved.getCode(), saved.getStatus().getValue()),
                httpRequest
        );

        return serviceMapper.toDto(saved);
    }

    @Transactional
    public ServiceDto updateService(
            Long id,
            UpdateServiceRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        WorkshopService existing = findServiceOrThrow(id);
        String normalizedCode = request.code().trim();

        if (serviceRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new ApiException(
                    "This service code is already in use by another service.",
                    HttpStatus.CONFLICT
            );
        }

        serviceMapper.updateEntity(existing, request);
        WorkshopService updated = serviceRepository.save(existing);

        auditService.log(
                resolveActor(currentUser),
                "SERVICE_UPDATED",
                "Services",
                String.format("Updated service details: %s (%s).", updated.getName(), updated.getCode()),
                httpRequest
        );

        return serviceMapper.toDto(updated);
    }

    @Transactional
    public ServiceDto updateServiceStatus(
            Long id,
            UpdateServiceStatusRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        WorkshopService existing = findServiceOrThrow(id);

        ServiceStatus targetStatus = (request != null && request.status() != null)
                ? request.status()
                : (existing.isActive() ? ServiceStatus.INACTIVE : ServiceStatus.ACTIVE);

        existing.setStatus(targetStatus);
        WorkshopService updated = serviceRepository.save(existing);

        auditService.log(
                resolveActor(currentUser),
                "SERVICE_STATUS_CHANGED",
                "Services",
                String.format("Changed service status for %s (%s) to %s.",
                        updated.getName(), updated.getCode(), targetStatus.getValue()),
                httpRequest
        );

        return serviceMapper.toDto(updated);
    }

    /**
     * Preserves historical data integrity by blocking permanent deletion of services,
     * matching AutoCare's original retention rule (use deactivation instead).
     */
    @Transactional(readOnly = true)
    public void deleteService(Long id) {
        findServiceOrThrow(id);
        throw new ApiException(
                "Services cannot be permanently deleted once created. You may deactivate the service instead.",
                HttpStatus.CONFLICT
        );
    }

    private WorkshopService findServiceOrThrow(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service", "id", id));
    }

    private User resolveActor(CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return null;
        }
        return userRepository.findById(currentUser.getId()).orElse(null);
    }

    private String formatServiceCode(long number) {
        return String.format("SRV-%03d", number);
    }
}
