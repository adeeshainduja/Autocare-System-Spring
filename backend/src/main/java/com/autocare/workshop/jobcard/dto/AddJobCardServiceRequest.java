package com.autocare.workshop.jobcard.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddJobCardServiceRequest(
        @NotNull(message = "Service ID is required.")
        Long serviceId,

        @DecimalMin(value = "0.00", message = "Custom price must be zero or greater.")
        BigDecimal customPrice,

        @DecimalMin(value = "0.01", message = "Quantity must be greater than zero.")
        BigDecimal quantity,

        @Size(max = 100, message = "Technician name must not exceed 100 characters.")
        String technicianName,

        @Size(max = 500, message = "Notes must not exceed 500 characters.")
        String notes,

        Long expectedVersion
) {
}
