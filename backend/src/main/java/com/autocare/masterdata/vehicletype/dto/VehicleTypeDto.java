package com.autocare.masterdata.vehicletype.dto;

import com.autocare.common.util.AppConstants;
import com.autocare.masterdata.vehicletype.entity.VehicleType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;

/**
 * Lightweight VehicleType DTO for selection dropdowns, management tables, and vehicle responses.
 * Exposes safe image endpoint URLs without leaking server filesystem paths.
 */
public record VehicleTypeDto(
        Long id,
        String name,
        String description,
        boolean enableCarpets,
        VehicleTypeStatus status,
        boolean hasImage,
        String imageUrl,
        int carpetCategoryCount,
        Long version
) {
    public static VehicleTypeDto fromEntity(VehicleType entity) {
        return fromEntity(entity, 0);
    }

    public static VehicleTypeDto fromEntity(VehicleType entity, int carpetCategoryCount) {
        if (entity == null) {
            return null;
        }
        boolean hasImage = entity.getImage() != null && !entity.getImage().isBlank();
        String imageUrl = hasImage
                ? AppConstants.API_V1_PREFIX + "/master-data/vehicle-types/" + entity.getId() + "/image"
                : null;
        return new VehicleTypeDto(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.isEnableCarpets(),
                entity.getStatus(),
                hasImage,
                imageUrl,
                carpetCategoryCount,
                entity.getVersion()
        );
    }
}
