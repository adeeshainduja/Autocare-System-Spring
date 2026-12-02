package com.autocare.inventory.payment.dto;

import com.autocare.inventory.payment.entity.SupplierPayment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SupplierPaymentDto(
        Long id,
        String paymentNumber,
        Long branchId,
        String branchCode,
        String branchName,
        Long supplierId,
        String supplierName,
        Long grnId,
        String grnNumber,
        BigDecimal grnTotalAmount,
        LocalDate paymentDate,
        BigDecimal amount,
        String paymentMethod,
        String referenceNumber,
        String notes,
        String status,
        Instant reversedAt,
        Long reversedById,
        String reversedByName,
        String reversalReason,
        Long createdById,
        String createdByName,
        Long version,
        Instant createdAt
) {
    public static SupplierPaymentDto fromEntity(SupplierPayment payment) {
        return new SupplierPaymentDto(
                payment.getId(),
                payment.getPaymentNumber(),
                payment.getBranch() != null ? payment.getBranch().getId() : null,
                payment.getBranch() != null ? payment.getBranch().getBranchCode() : null,
                payment.getBranch() != null ? payment.getBranch().getBranchName() : null,
                payment.getSupplier() != null ? payment.getSupplier().getId() : null,
                payment.getSupplier() != null ? payment.getSupplier().getName() : null,
                payment.getGrn() != null ? payment.getGrn().getId() : null,
                payment.getGrn() != null ? payment.getGrn().getGrnNumber() : null,
                payment.getGrn() != null ? payment.getGrn().getTotalAmount() : null,
                payment.getPaymentDate(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getReferenceNumber(),
                payment.getNotes(),
                payment.getStatus(),
                payment.getReversedAt(),
                payment.getReversedBy() != null ? payment.getReversedBy().getId() : null,
                payment.getReversedBy() != null ? payment.getReversedBy().getName() : null,
                payment.getReversalReason(),
                payment.getCreatedBy() != null ? payment.getCreatedBy().getId() : null,
                payment.getCreatedBy() != null ? payment.getCreatedBy().getName() : null,
                payment.getVersion(),
                payment.getCreatedAt()
        );
    }
}
