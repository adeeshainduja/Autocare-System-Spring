package com.autocare.inventory.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @NotBlank(message = "Product name is required.")
        @Size(max = 150, message = "Product name must not exceed 150 characters.")
        String name,

        @Size(max = 50, message = "SKU must not exceed 50 characters.")
        String sku,

        @Size(max = 1000, message = "Description must not exceed 1000 characters.")
        String description,

        @NotNull(message = "Unit of measurement is required.")
        Long uomId,

        Long preferredSupplierId,

        @DecimalMin(value = "0.00", message = "Minimum stock cannot be negative.")
        BigDecimal minStock,

        @DecimalMin(value = "0.00", message = "Maximum stock cannot be negative.")
        BigDecimal maxStock,

        @NotNull(message = "Selling price is required.")
        @DecimalMin(value = "0.00", message = "Selling price must be 0 or higher.")
        BigDecimal sellingPrice,

        Boolean isActive,

        Boolean removeImage,

        @NotNull(message = "Expected product version is required.")
        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
}
