package com.autocare.masterdata.vehicletype.dto;

import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;

/**
 * Lightweight VehicleType DTO for selection dropdowns and vehicle responses.
 */
public record VehicleTypeDto(
        Long id,
        String name,
        String description,
        boolean enableCarpets,
        VehicleTypeStatus status
) {
    public static VehicleTypeDto fromEntity(VehicleType entity) {
        if (entity == null) {
            return null;
        }
        return new VehicleTypeDto(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.isEnableCarpets(),
                entity.getStatus()
        );
    }
}
