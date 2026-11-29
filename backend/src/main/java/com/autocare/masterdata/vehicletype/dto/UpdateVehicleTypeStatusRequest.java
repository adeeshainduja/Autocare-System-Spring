package com.autocare.masterdata.vehicletype.dto;

import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Validated request payload for activating or deactivating a Vehicle Type (Admin only).
 */
public record UpdateVehicleTypeStatusRequest(
        @NotNull(message = "Vehicle type status is required.")
        VehicleTypeStatus status
) {
}
