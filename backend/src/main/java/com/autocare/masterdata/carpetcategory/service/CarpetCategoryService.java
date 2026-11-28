package com.autocare.masterdata.carpetcategory.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.masterdata.carpetcategory.dto.CarpetCategoryDto;
import com.autocare.masterdata.carpetcategory.dto.CreateCarpetCategoryRequest;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import com.autocare.masterdata.carpetcategory.repository.CarpetCategoryRepository;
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
import java.util.List;
import java.util.Set;

/**
 * Business logic for shared Carpet Category Master Data (Section 3.2.3).
 * Uses deactivation rather than hard deletion to protect historical operational integrity.
 */
@Service
public class CarpetCategoryService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name", "status", "createdAt", "updatedAt");

    private final CarpetCategoryRepository carpetCategoryRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public CarpetCategoryService(
            CarpetCategoryRepository carpetCategoryRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.carpetCategoryRepository = carpetCategoryRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<CarpetCategoryDto> listCarpetCategories(boolean activeOnly) {
        List<CarpetCategory> categories = activeOnly
                ? carpetCategoryRepository.findByStatusOrderByNameAsc(CarpetCategoryStatus.ACTIVE)
                : carpetCategoryRepository.findAllByOrderByNameAsc();
        return categories.stream().map(CarpetCategoryDto::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public Page<CarpetCategoryDto> listCarpetCategoriesPaged(
            String search,
            CarpetCategoryStatus status,
            Pageable pageable
    ) {
        validateSortFields(pageable.getSort());
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Specification<CarpetCategory> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), pattern));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return carpetCategoryRepository.findAll(spec, pageable).map(CarpetCategoryDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public CarpetCategoryDto getCarpetCategoryById(Long id) {
        return CarpetCategoryDto.fromEntity(findOrThrow(id));
    }

    @Transactional
    public CarpetCategoryDto createCarpetCategory(
            CreateCarpetCategoryRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String name = request.name().trim();
        if (carpetCategoryRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException(
                    String.format("Carpet category '%s' already exists.", name),
                    HttpStatus.CONFLICT
            );
        }

        CarpetCategory entity = new CarpetCategory();
        entity.setName(name);
        entity.setStatus(request.status() != null ? request.status() : CarpetCategoryStatus.ACTIVE);

        CarpetCategory saved;
        try {
            saved = carpetCategoryRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    String.format("Carpet category '%s' already exists.", name),
                    HttpStatus.CONFLICT
            );
        }

        auditService.log(
                resolveActor(currentUser),
                "CARPET_CATEGORY_CREATED",
                "Carpet Categories",
                String.format("Created carpet category #%d: %s.", saved.getId(), saved.getName()),
                httpRequest
        );

        return CarpetCategoryDto.fromEntity(saved);
    }

    @Transactional
    public CarpetCategoryDto updateCarpetCategoryStatus(
            Long id,
            CarpetCategoryStatus status,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        CarpetCategory entity = findOrThrow(id);
        entity.setStatus(status);
        CarpetCategory updated = carpetCategoryRepository.save(entity);

        auditService.log(
                resolveActor(currentUser),
                "CARPET_CATEGORY_STATUS_CHANGED",
                "Carpet Categories",
                String.format("Changed carpet category #%d (%s) status to %s.",
                        updated.getId(), updated.getName(), status.getValue()),
                httpRequest
        );

        return CarpetCategoryDto.fromEntity(updated);
    }

    public void deleteCarpetCategory(Long id) {
        findOrThrow(id);
        throw new ApiException(
                "Carpet categories cannot be permanently deleted. Please deactivate the category instead to preserve historical records.",
                HttpStatus.CONFLICT
        );
    }

    private CarpetCategory findOrThrow(Long id) {
        return carpetCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CarpetCategory", "id", id));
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
}
