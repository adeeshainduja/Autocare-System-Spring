package com.autocare.masterdata.vehicletype.dto;

import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for updating an existing Vehicle Type (Admin only).
 */
public record UpdateVehicleTypeRequest(
        @NotBlank(message = "Vehicle type name is required.")
        @Size(max = 100, message = "Vehicle type name must not exceed 100 characters.")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters.")
        String description,

        @NotNull(message = "Carpet support flag is required.")
        Boolean enableCarpets,

        @NotNull(message = "Vehicle type status is required.")
        VehicleTypeStatus status,

        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
    public UpdateVehicleTypeRequest(
            String name,
            String description,
            Boolean enableCarpets,
            VehicleTypeStatus status
    ) {
        this(name, description, enableCarpets, status, null);
    }
}
