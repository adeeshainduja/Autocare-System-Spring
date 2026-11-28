package com.autocare.inventory.supplier.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateSupplierRequest(
        @NotBlank(message = "Supplier name is required.")
        @Size(max = 150, message = "Supplier name must not exceed 150 characters.")
        String name,

        @Size(max = 50, message = "Registration number must not exceed 50 characters.")
        String registrationNumber,

        @Size(max = 500, message = "Address must not exceed 500 characters.")
        String address,

        @Size(max = 30, message = "Mobile number must not exceed 30 characters.")
        String mobile,

        @Size(max = 30, message = "Fax number must not exceed 30 characters.")
        String fax,

        @Size(max = 30, message = "Office phone must not exceed 30 characters.")
        String officePhone,

        Boolean isActive,

        @NotNull(message = "Expected supplier version is required.")
        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
}
