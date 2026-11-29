package com.autocare.masterdata.carpetcategory.dto;

import com.autocare.masterdata.carpetcategory.entity.CarpetCategoryStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateCarpetCategoryStatusRequest(
        @NotNull(message = "Carpet category status is required.")
        CarpetCategoryStatus status
) {
}
