package com.autocare.masterdata.vehicletype.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Validated request payload for updating a Vehicle Type's carpet tracking flag
 * and associated Carpet Category IDs atomically (Admin only).
 */
public record UpdateVehicleTypeCarpetSettingsRequest(
        @NotNull(message = "Enable carpets flag is required.")
        Boolean enableCarpets,

        List<Long> carpetCategoryIds,

        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
    public UpdateVehicleTypeCarpetSettingsRequest(Boolean enableCarpets, List<Long> carpetCategoryIds) {
        this(enableCarpets, carpetCategoryIds, null);
    }
}
