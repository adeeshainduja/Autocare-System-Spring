package com.autocare.inventory.supplier.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateSupplierStatusRequest(
        @NotNull(message = "Supplier active status is required.")
        Boolean isActive,

        @NotNull(message = "Expected supplier version is required.")
        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
}
