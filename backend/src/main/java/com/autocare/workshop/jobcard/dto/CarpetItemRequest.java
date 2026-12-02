package com.autocare.workshop.jobcard.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CarpetItemRequest(
        @NotNull(message = "Carpet category is required.")
        Long carpetCategoryId,

        @NotNull(message = "Carpet quantity is required.")
        @Min(value = 1, message = "Carpet quantity must be at least 1.")
        Integer quantity
) {
}
