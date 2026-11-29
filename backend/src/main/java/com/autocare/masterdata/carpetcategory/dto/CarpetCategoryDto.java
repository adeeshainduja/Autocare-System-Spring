package com.autocare.masterdata.carpetcategory.dto;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategory;
import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;

public record CarpetCategoryDto(
        Long id,
        String name,
        CarpetCategoryStatus status
) {
    public static CarpetCategoryDto fromEntity(CarpetCategory entity) {
        if (entity == null) {
            return null;
        }
        return new CarpetCategoryDto(entity.getId(), entity.getName(), entity.getStatus());
    }
}
