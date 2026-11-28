package com.autocare.inventory.product.service;

import com.autocare.audit.service.AuditService;
import com.autocare.common.exception.ApiException;
import com.autocare.common.exception.ResourceNotFoundException;
import com.autocare.inventory.product.dto.CreateProductRequest;
import com.autocare.inventory.product.dto.ProductDto;
import com.autocare.inventory.product.dto.UpdateProductRequest;
import com.autocare.inventory.product.dto.UpdateProductStatusRequest;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.product.repository.ProductRepository;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.supplier.repository.SupplierRepository;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;
import com.autocare.inventory.uom.repository.UnitOfMeasurementRepository;
import com.autocare.security.authentication.CustomUserDetails;
import com.autocare.user.entity.User;
import com.autocare.user.repository.UserRepository;
import jakarta.persistence.criteria.JoinType;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Business logic for Global Product Master Data (Phase 5.2).
 */
@Service
public class ProductService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "sku", "sellingPrice", "active", "createdAt", "updatedAt"
    );

    private final ProductRepository productRepository;
    private final UnitOfMeasurementRepository uomRepository;
    private final SupplierRepository supplierRepository;
    private final ProductImageService productImageService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ProductService(
            ProductRepository productRepository,
            UnitOfMeasurementRepository uomRepository,
            SupplierRepository supplierRepository,
            ProductImageService productImageService,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.productRepository = productRepository;
        this.uomRepository = uomRepository;
        this.supplierRepository = supplierRepository;
        this.productImageService = productImageService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<ProductDto> listProducts(String search, Long supplierId, String status, Pageable pageable) {
        if (search != null && search.trim().length() > 150) {
            throw new ApiException("Search query must not exceed 150 characters.", HttpStatus.BAD_REQUEST);
        }

        Pageable boundedPageable = sanitizePageable(pageable);
        Boolean activeFilter = parseStatusFilter(status);

        Specification<Product> spec = (root, query, cb) -> {
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("uom", JoinType.INNER);
                root.fetch("preferredSupplier", JoinType.LEFT);
            }

            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("sku")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)
                ));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("preferredSupplier").get("id"), supplierId));
            }
            if (activeFilter != null) {
                predicates.add(cb.equal(root.get("active"), activeFilter));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return productRepository.findAll(spec, boundedPageable).map(ProductDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long id) {
        Product product = productRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", id));
        return ProductDto.fromEntity(product);
    }

    @Transactional
    public ProductDto createProduct(
            CreateProductRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        String normalizedSku = normalizeOptional(request.sku());
        if (normalizedSku != null && productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new ApiException("This product code / SKU is already registered.", HttpStatus.CONFLICT);
        }

        UnitOfMeasurement uom = resolveActiveUom(request.uomId());
        Supplier supplier = resolvePreferredSupplier(request.preferredSupplierId(), null);

        BigDecimal minStock = normalizeDecimal(request.minStock(), BigDecimal.ZERO);
        BigDecimal maxStock = request.maxStock() != null ? normalizeDecimal(request.maxStock(), null) : null;
        validateStockBounds(minStock, maxStock);
        BigDecimal sellingPrice = normalizeDecimal(request.sellingPrice(), BigDecimal.ZERO);

        Product product = new Product();
        product.setName(request.name().trim());
        product.setSku(normalizedSku);
        product.setDescription(normalizeOptional(request.description()));
        product.setUom(uom);
        product.setPreferredSupplier(supplier);
        product.setMinStock(minStock);
        product.setMaxStock(maxStock);
        product.setSellingPrice(sellingPrice);
        product.setActive(request.isActive() == null || request.isActive());

        Product saved;
        try {
            saved = productRepository.saveAndFlush(product);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("This product code / SKU is already registered.", HttpStatus.CONFLICT);
        }

        auditService.log(
                resolveActor(currentUser),
                "PRODUCT_CREATED",
                "Products",
                String.format("Created product #%d (%s, SKU: %s).",
                        saved.getId(), saved.getName(), saved.getSku() != null ? saved.getSku() : "N/A"),
                httpRequest
        );

        return ProductDto.fromEntity(saved);
    }

    @Transactional
    public ProductDto updateProduct(
            Long id,
            UpdateProductRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Product existing = productRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", id));

        if (!existing.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Product record was modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        String normalizedSku = normalizeOptional(request.sku());
        if (normalizedSku != null && productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, id)) {
            throw new ApiException("This product code / SKU is already registered.", HttpStatus.CONFLICT);
        }

        UnitOfMeasurement uom = existing.getUom().getId().equals(request.uomId())
                ? existing.getUom()
                : resolveActiveUom(request.uomId());

        Long currentSupplierId = existing.getPreferredSupplier() != null ? existing.getPreferredSupplier().getId() : null;
        Supplier supplier = resolvePreferredSupplier(request.preferredSupplierId(), currentSupplierId);

        BigDecimal minStock = normalizeDecimal(request.minStock(), BigDecimal.ZERO);
        BigDecimal maxStock = request.maxStock() != null ? normalizeDecimal(request.maxStock(), null) : null;
        validateStockBounds(minStock, maxStock);
        BigDecimal sellingPrice = normalizeDecimal(request.sellingPrice(), BigDecimal.ZERO);

        existing.setName(request.name().trim());
        existing.setSku(normalizedSku);
        existing.setDescription(normalizeOptional(request.description()));
        existing.setUom(uom);
        existing.setPreferredSupplier(supplier);
        existing.setMinStock(minStock);
        existing.setMaxStock(maxStock);
        existing.setSellingPrice(sellingPrice);
        if (request.isActive() != null) {
            existing.setActive(request.isActive());
        }

        String imageToDeleteAfterCommit = null;
        if (Boolean.TRUE.equals(request.removeImage()) && existing.getImagePath() != null) {
            imageToDeleteAfterCommit = existing.getImagePath();
            existing.setImagePath(null);
        }

        Product updated;
        try {
            updated = productRepository.saveAndFlush(existing);
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Product record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException("This product code / SKU is already registered.", HttpStatus.CONFLICT);
        }

        if (imageToDeleteAfterCommit != null) {
            productImageService.scheduleDeleteAfterCommit(imageToDeleteAfterCommit);
        }

        auditService.log(
                resolveActor(currentUser),
                "PRODUCT_UPDATED",
                "Products",
                String.format("Updated product #%d (%s).", updated.getId(), updated.getName()),
                httpRequest
        );

        return ProductDto.fromEntity(updated);
    }

    @Transactional
    public ProductDto updateProductStatus(
            Long id,
            UpdateProductStatusRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Product existing = productRepository.findByIdWithDetailsForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", id));

        if (!existing.getVersion().equals(request.expectedVersion())) {
            throw new ApiException(
                    "Product record was modified by another administrator. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        boolean nextActive = Boolean.TRUE.equals(request.isActive());
        existing.setActive(nextActive);

        Product updated;
        try {
            updated = productRepository.saveAndFlush(existing);
        } catch (OptimisticLockingFailureException ex) {
            throw new ApiException(
                    "Product record was modified concurrently. Please refresh and try again.",
                    HttpStatus.CONFLICT
            );
        }

        auditService.log(
                resolveActor(currentUser),
                "PRODUCT_STATUS_CHANGED",
                "Products",
                String.format("Changed product #%d (%s) status to %s.",
                        updated.getId(), updated.getName(), nextActive ? "active" : "inactive"),
                httpRequest
        );

        return ProductDto.fromEntity(updated);
    }

    @Transactional
    public void deleteProduct(Long id, CustomUserDetails currentUser, HttpServletRequest httpRequest) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", id));
        String productName = existing.getName();
        String imagePath = existing.getImagePath();

        try {
            productRepository.delete(existing);
            productRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    String.format(
                            "Cannot delete product '%s' because stock batches or purchase history exists. You may deactivate it instead.",
                            productName
                    ),
                    HttpStatus.CONFLICT
            );
        }

        if (imagePath != null) {
            productImageService.scheduleDeleteAfterCommit(imagePath);
        }

        auditService.log(
                resolveActor(currentUser),
                "PRODUCT_DELETED",
                "Products",
                String.format("Deleted product #%d (%s).", id, productName),
                httpRequest
        );
    }

    private UnitOfMeasurement resolveActiveUom(Long uomId) {
        UnitOfMeasurement uom = uomRepository.findById(uomId)
                .orElseThrow(() -> new ApiException("The selected unit of measurement is invalid.", HttpStatus.BAD_REQUEST));
        if (!uom.isActive()) {
            throw new ApiException("The selected unit of measurement is inactive.", HttpStatus.BAD_REQUEST);
        }
        return uom;
    }

    private Supplier resolvePreferredSupplier(Long supplierId, Long currentlyAssignedSupplierId) {
        if (supplierId == null) {
            return null;
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ApiException("The selected preferred supplier does not exist.", HttpStatus.BAD_REQUEST));
        if (!supplier.isActive() && !supplierId.equals(currentlyAssignedSupplierId)) {
            throw new ApiException("The selected preferred supplier is inactive.", HttpStatus.BAD_REQUEST);
        }
        return supplier;
    }

    private void validateStockBounds(BigDecimal minStock, BigDecimal maxStock) {
        if (maxStock != null && maxStock.compareTo(minStock) < 0) {
            throw new ApiException("Maximum stock cannot be less than minimum stock.", HttpStatus.BAD_REQUEST);
        }
    }

    private BigDecimal normalizeDecimal(BigDecimal value, BigDecimal defaultVal) {
        if (value == null) {
            return defaultVal != null ? defaultVal.setScale(2, RoundingMode.HALF_UP) : null;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private Boolean parseStatusFilter(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toLowerCase();
        if ("active".equals(normalized) || "true".equals(normalized)) return Boolean.TRUE;
        if ("inactive".equals(normalized) || "false".equals(normalized)) return Boolean.FALSE;
        throw new ApiException("Product status filter must be 'active' or 'inactive'.", HttpStatus.BAD_REQUEST);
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
