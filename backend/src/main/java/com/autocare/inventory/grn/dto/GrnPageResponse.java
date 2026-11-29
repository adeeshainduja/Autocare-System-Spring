package com.autocare.inventory.grn.dto;

import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;

public record GrnPageResponse(
        List<GrnDto> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        long branchTotalCount,
        long branchDraftCount,
        BigDecimal branchConfirmedTotalValue
) {
    public static GrnPageResponse of(
            Page<GrnDto> page,
            long branchTotalCount,
            long branchDraftCount,
            BigDecimal branchConfirmedTotalValue
    ) {
        return new GrnPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                branchTotalCount,
                branchDraftCount,
                branchConfirmedTotalValue != null ? branchConfirmedTotalValue : BigDecimal.ZERO
        );
    }
}
