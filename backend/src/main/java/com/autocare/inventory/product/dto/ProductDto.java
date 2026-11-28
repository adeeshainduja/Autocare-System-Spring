package com.autocare.inventory.product.dto;

import com.autocare.common.util.AppConstants;
import com.autocare.inventory.grn.service.GrnQuantityValidator;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.supplier.entity.Supplier;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductDto(
        Long id,
        String sku,
        String name,
        String description,
        Long uomId,
        String uomName,
        String uomCode,
        boolean allowsFractionalQuantity,
        Long preferredSupplierId,
        String preferredSupplierName,
        BigDecimal minStock,
        BigDecimal maxStock,
        BigDecimal sellingPrice,
        boolean hasImage,
        String imageUrl,
        boolean isActive,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProductDto fromEntity(Product entity) {
        if (entity == null) {
            return null;
        }
        UnitOfMeasurement uom = entity.getUom();
        Supplier supplier = entity.getPreferredSupplier();
        boolean hasImage = entity.getImagePath() != null && !entity.getImagePath().isBlank();
        String imageUrl = hasImage
                ? AppConstants.API_V1_PREFIX + "/inventory/products/" + entity.getId() + "/image"
                : null;
        return new ProductDto(
                entity.getId(),
                entity.getSku(),
                entity.getName(),
                entity.getDescription(),
                uom != null ? uom.getId() : null,
                uom != null ? uom.getName() : null,
                uom != null ? uom.getCode() : null,
                GrnQuantityValidator.allowsFractional(uom),
                supplier != null ? supplier.getId() : null,
                supplier != null ? supplier.getName() : null,
                entity.getMinStock(),
                entity.getMaxStock(),
                entity.getSellingPrice(),
                hasImage,
                imageUrl,
                entity.isActive(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
