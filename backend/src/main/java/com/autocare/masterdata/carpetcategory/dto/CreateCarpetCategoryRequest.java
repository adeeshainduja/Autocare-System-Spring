package com.autocare.masterdata.carpetcategory.dto;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCarpetCategoryRequest(
        @NotBlank(message = "Carpet category name is required.")
        @Size(max = 100, message = "Carpet category name must not exceed 100 characters.")
        String name,

        CarpetCategoryStatus status
) {
}
