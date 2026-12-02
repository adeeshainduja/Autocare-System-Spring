package com.autocare.workshop.jobcard.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateJobCardServiceRequest(
        @DecimalMin(value = "0.00", message = "Custom price must be zero or greater.")
        BigDecimal customPrice,

        @DecimalMin(value = "0.00", message = "Quantity must be zero or greater.")
        BigDecimal quantity,

        String action,

        @Size(max = 100, message = "Technician name must not exceed 100 characters.")
        String technicianName,

        @Size(max = 500, message = "Notes must not exceed 500 characters.")
        String notes,

        Long expectedVersion
) {
}
