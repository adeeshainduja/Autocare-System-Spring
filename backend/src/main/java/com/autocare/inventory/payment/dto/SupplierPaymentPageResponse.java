package com.autocare.inventory.payment.dto;

import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;

public record SupplierPaymentPageResponse(
        List<SupplierPaymentDto> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal completedTotalAmount,
        long completedCount,
        long reversedCount
) {
    public static SupplierPaymentPageResponse of(
            Page<SupplierPaymentDto> page,
            BigDecimal completedTotalAmount,
            long completedCount,
            long reversedCount
    ) {
        return new SupplierPaymentPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                completedTotalAmount != null ? completedTotalAmount : BigDecimal.ZERO,
                completedCount,
                reversedCount
        );
    }
}
