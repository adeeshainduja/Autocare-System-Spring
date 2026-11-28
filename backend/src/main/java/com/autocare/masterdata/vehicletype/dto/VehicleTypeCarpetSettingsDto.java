package com.autocare.masterdata.vehicletype.dto;

import com.autocare.masterdata.carpetcategory.dto.CarpetCategoryDto;

import java.util.List;

/**
 * Reusable DTO exposing Vehicle Type carpet configuration and applicable categories
 * for Admin configuration and future Job Card operational lookups.
 */
public record VehicleTypeCarpetSettingsDto(
        Long vehicleTypeId,
        boolean enableCarpets,
        List<CarpetCategoryDto> categories,
        Long version
) {
}
