package com.autocare.masterdata.vehicletype.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.carpetcategory.dto.CarpetCategoryDto;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import com.autocare.masterdata.carpetcategory.repository.CarpetCategoryRepository;
import com.autocare.masterdata.vehicletype.dto.CreateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeCarpetSettingsRequest;
import com.autocare.masterdata.vehicletype.dto.UpdateVehicleTypeRequest;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeCarpetSettingsDto;
import com.autocare.masterdata.vehicletype.dto.VehicleTypeDto;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import com.autocare.masterdata.vehicletype.repository.VehicleTypeRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business logic for Vehicle Type Master Data Administration (Section 3.2.1).
 * Preserves legacy rule forbidding permanent deletion of vehicle types.
 */
@Service
public class VehicleTypeService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name", "status", "enableCarpets", "createdAt", "updatedAt");

    private final VehicleTypeRepository vehicleTypeRepository;
    private final CarpetCategoryRepository carpetCategoryRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public VehicleTypeService(
            VehicleTypeRepository vehicleTypeRepository,
            CarpetCategoryRepository carpetCategoryRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.vehicleTypeRepository = vehicleTypeRepository;
        this.carpetCategoryRepository = carpetCategoryRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<VehicleTypeDto> listVehicleTypesPaged(String search, VehicleTypeStatus status, Pageable pageable) {
        validateSortFields(pageable.getSort());
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Specification<VehicleType> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)
                ));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<VehicleType> page = vehicleTypeRepository.findAll(spec, pageable);
        List<Long> ids = page.getContent().stream().map(VehicleType::getId).toList();
        Map<Long, Integer> counts = fetchCarpetCategoryCounts(ids);
        return page.map(vt -> VehicleTypeDto.fromEntity(vt, counts.getOrDefault(vt.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public VehicleTypeDto getVehicleTypeById(Long id) {
        VehicleType entity = findOrThrow(id);
        return VehicleTypeDto.fromEntity(entity);
    }

    @Transactional
    public VehicleTypeDto createVehicleType(
            CreateVehicleTypeRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String name = request.name().trim();
        if (vehicleTypeRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException("This vehicle type already exists.", HttpStatus.CONFLICT);
        }

        VehicleType entity = new VehicleType();
        entity.setName(name);
        entity.setDescription(normalizeOptional(request.description()));
        entity.setEnableCarpets(Boolean.TRUE.equals(request.enableCarpets()));
        entity.setStatus(request.status() != null ? request.status() : VehicleTypeStatus.ACTIVE);

        VehicleType saved;
        try {
            saved = vehicleTypeRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("This vehicle type already exists.", HttpStatus.CONFLICT);
        }

        auditService.log(
                resolveActor(currentUser),
                "VEHICLE_TYPE_CREATED",
                "Vehicle Types",
                String.format("Added new vehicle type #%d: %s (Carpets: %s).",
                        saved.getId(), saved.getName(), saved.isEnableCarpets() ? "Enabled" : "Disabled"),
                httpRequest
        );

        return VehicleTypeDto.fromEntity(saved);
    }

    @Transactional
    public VehicleTypeDto updateVehicleType(
            Long id,
            UpdateVehicleTypeRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleType entity = vehicleTypeRepository.findByIdWithCarpetCategoriesForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", id));

        if (request.expectedVersion() != null && !entity.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Vehicle type settings were modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        String name = request.name().trim();

        if (vehicleTypeRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ApiException("This vehicle type already exists.", HttpStatus.CONFLICT);
        }

        entity.setName(name);
        entity.setDescription(normalizeOptional(request.description()));
        boolean enableCarpets = Boolean.TRUE.equals(request.enableCarpets());
        entity.setEnableCarpets(enableCarpets);
        entity.setStatus(request.status());
        if (!enableCarpets) {
            entity.getCarpetCategories().clear();
        }

        VehicleType updated;
        try {
            updated = vehicleTypeRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("This vehicle type already exists.", HttpStatus.CONFLICT);
        }

        auditService.log(
                resolveActor(currentUser),
                "VEHICLE_TYPE_UPDATED",
                "Vehicle Types",
                String.format("Updated vehicle type #%d: %s (Carpets: %s).",
                        updated.getId(), updated.getName(), updated.isEnableCarpets() ? "Enabled" : "Disabled"),
                httpRequest
        );

        return VehicleTypeDto.fromEntity(updated, updated.getCarpetCategories().size());
    }

    @Transactional
    public VehicleTypeDto updateVehicleTypeStatus(
            Long id,
            VehicleTypeStatus newStatus,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleType entity = findOrThrow(id);
        entity.setStatus(newStatus);
        VehicleType updated = vehicleTypeRepository.save(entity);

        auditService.log(
                resolveActor(currentUser),
                "VEHICLE_TYPE_STATUS_CHANGED",
                "Vehicle Types",
                String.format("Changed vehicle type status for #%d (%s) to %s.",
                        updated.getId(), updated.getName(), newStatus.getValue()),
                httpRequest
        );

        return VehicleTypeDto.fromEntity(updated);
    }

    public void deleteVehicleType(Long id) {
        findOrThrow(id);
        throw new ApiException(
                "Vehicle types cannot be permanently deleted once created. You may deactivate the vehicle type instead.",
                HttpStatus.CONFLICT
        );
    }

    /**
     * Reusable lookup for future Job Cards: returns only active eligible categories
     * when the Vehicle Type itself is active and has carpets enabled.
     */
    @Transactional(readOnly = true)
    public VehicleTypeCarpetSettingsDto getCarpetCategoriesForJobCard(Long vehicleTypeId) {
        VehicleType vt = vehicleTypeRepository.findByIdWithCarpetCategories(vehicleTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", vehicleTypeId));

        if (!vt.isActive() || !vt.isEnableCarpets()) {
            return new VehicleTypeCarpetSettingsDto(vt.getId(), vt.isEnableCarpets(), List.of(), vt.getVersion());
        }

        List<CarpetCategoryDto> eligible = vt.getCarpetCategories().stream()
                .filter(CarpetCategory::isActive)
                .sorted(Comparator.comparing(CarpetCategory::getName, String.CASE_INSENSITIVE_ORDER))
                .map(CarpetCategoryDto::fromEntity)
                .toList();

        return new VehicleTypeCarpetSettingsDto(vt.getId(), true, eligible, vt.getVersion());
    }

    @Transactional(readOnly = true)
    public VehicleTypeCarpetSettingsDto getCarpetSettings(Long vehicleTypeId) {
        VehicleType vt = vehicleTypeRepository.findByIdWithCarpetCategories(vehicleTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", vehicleTypeId));

        List<CarpetCategoryDto> assigned = vt.getCarpetCategories().stream()
                .sorted(Comparator.comparing(CarpetCategory::getName, String.CASE_INSENSITIVE_ORDER))
                .map(CarpetCategoryDto::fromEntity)
                .toList();

        return new VehicleTypeCarpetSettingsDto(vt.getId(), vt.isEnableCarpets(), assigned, vt.getVersion());
    }

    @Transactional
    public VehicleTypeCarpetSettingsDto updateCarpetSettings(
            Long vehicleTypeId,
            UpdateVehicleTypeCarpetSettingsRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        VehicleType vt = vehicleTypeRepository.findByIdWithCarpetCategoriesForUpdate(vehicleTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", vehicleTypeId));

        if (request.expectedVersion() != null && !vt.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Carpet settings were modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        Set<Long> previouslyAssignedIds = vt.getCarpetCategories().stream()
                .map(CarpetCategory::getId)
                .collect(Collectors.toSet());

        boolean enableCarpets = Boolean.TRUE.equals(request.enableCarpets());
        vt.setEnableCarpets(enableCarpets);

        if (!enableCarpets) {
            vt.getCarpetCategories().clear();
        } else {
            List<Long> rawIds = request.carpetCategoryIds() != null ? request.carpetCategoryIds() : List.of();
            Set<Long> uniqueIds = new LinkedHashSet<>(rawIds);
            if (uniqueIds.contains(null)) {
                throw new ApiException("Carpet category IDs cannot contain null values.", HttpStatus.BAD_REQUEST);
            }

            if (uniqueIds.isEmpty()) {
                vt.getCarpetCategories().clear();
            } else {
                List<CarpetCategory> found = carpetCategoryRepository.findAllById(uniqueIds);
                if (found.size() != uniqueIds.size()) {
                    throw new ApiException("One or more selected carpet categories do not exist.", HttpStatus.BAD_REQUEST);
                }
                for (CarpetCategory cat : found) {
                    // Allow preserving an already-assigned inactive category, but block newly assigning an inactive one
                    if (!cat.isActive() && !previouslyAssignedIds.contains(cat.getId())) {
                        throw new ApiException(
                                String.format("Carpet category '%s' is inactive and cannot be assigned.", cat.getName()),
                                HttpStatus.BAD_REQUEST
                        );
                    }
                }
                vt.getCarpetCategories().clear();
                vt.getCarpetCategories().addAll(found);
            }
        }

        VehicleType saved = vehicleTypeRepository.saveAndFlush(vt);

        auditService.log(
                resolveActor(currentUser),
                "VEHICLE_TYPE_CARPET_SETTINGS_UPDATED",
                "Vehicle Types",
                String.format("Updated carpet settings for vehicle type #%d (%s): enableCarpets=%s, categories=%d.",
                        saved.getId(), saved.getName(), saved.isEnableCarpets(), saved.getCarpetCategories().size()),
                httpRequest
        );

        List<CarpetCategoryDto> resultCategories = saved.getCarpetCategories().stream()
                .sorted(Comparator.comparing(CarpetCategory::getName, String.CASE_INSENSITIVE_ORDER))
                .map(CarpetCategoryDto::fromEntity)
                .toList();

        return new VehicleTypeCarpetSettingsDto(saved.getId(), saved.isEnableCarpets(), resultCategories, saved.getVersion());
    }

    private Map<Long, Integer> fetchCarpetCategoryCounts(List<Long> vehicleTypeIds) {
        if (vehicleTypeIds == null || vehicleTypeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : vehicleTypeRepository.countCarpetCategoriesByVehicleTypeIds(vehicleTypeIds)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        return counts;
    }

    private VehicleType findOrThrow(Long id) {
        return vehicleTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleType", "id", id));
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
