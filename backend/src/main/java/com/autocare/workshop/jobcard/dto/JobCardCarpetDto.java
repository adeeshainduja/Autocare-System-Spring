package com.autocare.workshop.jobcard.dto;

import com.autocare.workshop.jobcard.entity.JobCardCarpet;

public record JobCardCarpetDto(
        Long id,
        Long carpetCategoryId,
        String categoryName,
        Integer quantity
) {
    public static JobCardCarpetDto fromEntity(JobCardCarpet carpet) {
        return new JobCardCarpetDto(
                carpet.getId(),
                carpet.getCarpetCategory() != null ? carpet.getCarpetCategory().getId() : null,
                carpet.getCategoryName(),
                carpet.getQuantity()
        );
    }
}
