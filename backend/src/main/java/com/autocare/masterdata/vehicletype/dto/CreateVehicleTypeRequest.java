package com.autocare.masterdata.vehicletype.dto;

import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for creating a new Vehicle Type (Admin only).
 */
public record CreateVehicleTypeRequest(
        @NotBlank(message = "Vehicle type name is required.")
        @Size(max = 100, message = "Vehicle type name must not exceed 100 characters.")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters.")
        String description,

        Boolean enableCarpets,

        VehicleTypeStatus status
) {
}
