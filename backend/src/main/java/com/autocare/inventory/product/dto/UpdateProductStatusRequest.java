package com.autocare.inventory.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateProductStatusRequest(
        @NotNull(message = "Product active status is required.")
        Boolean isActive,

        @NotNull(message = "Expected product version is required.")
        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
}
