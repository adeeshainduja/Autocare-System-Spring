package com.autocare.inventory.grn.dto;

import com.autocare.inventory.grn.entity.GoodsReceivedNote;
import com.autocare.inventory.payment.dto.SupplierPaymentDto;
import com.autocare.inventory.stock.dto.StockBatchDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record GrnDto(
        Long id,
        String grnNumber,
        Long branchId,
        String branchCode,
        String branchName,
        Long supplierId,
        String supplierName,
        String supplierInvoiceNumber,
        LocalDate receivedDate,
        String status,
        BigDecimal totalAmount,
        String notes,
        boolean hasAttachment,
        String attachmentUrl,
        Instant postedAt,
        Long postedById,
        String postedByName,
        Long createdById,
        String createdByName,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        List<GrnItemDto> items,
        List<StockBatchDto> batches,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        String paymentStatus,
        List<SupplierPaymentDto> payments
) {
    public static GrnDto fromSummaryEntity(GoodsReceivedNote grn) {
        return fromEntity(grn, false, List.of(), BigDecimal.ZERO, List.of());
    }

    public static GrnDto fromSummaryEntity(GoodsReceivedNote grn, BigDecimal paidAmount) {
        return fromEntity(grn, false, List.of(), paidAmount, List.of());
    }

    public static GrnDto fromDetailEntity(GoodsReceivedNote grn) {
        return fromEntity(grn, true, List.of(), BigDecimal.ZERO, List.of());
    }

    public static GrnDto fromDetailEntity(GoodsReceivedNote grn, List<StockBatchDto> batches) {
        return fromEntity(grn, true, batches != null ? batches : List.of(), BigDecimal.ZERO, List.of());
    }

    public static GrnDto fromDetailEntity(
            GoodsReceivedNote grn,
            List<StockBatchDto> batches,
            BigDecimal paidAmount,
            List<SupplierPaymentDto> payments
    ) {
        return fromEntity(
                grn,
                true,
                batches != null ? batches : List.of(),
                paidAmount,
                payments != null ? payments : List.of()
        );
    }

    private static GrnDto fromEntity(
            GoodsReceivedNote grn,
            boolean includeItems,
            List<StockBatchDto> batches,
            BigDecimal rawPaidAmount,
            List<SupplierPaymentDto> payments
    ) {
        boolean hasAttachment = grn.getInvoiceAttachment() != null && !grn.getInvoiceAttachment().isBlank();
        String attachmentUrl = hasAttachment
                ? "/api/v1/inventory/grns/" + grn.getId() + "/attachment"
                : null;

        List<GrnItemDto> itemDtos = includeItems && grn.getItems() != null
                ? grn.getItems().stream().map(GrnItemDto::fromEntity).toList()
                : List.of();

        BigDecimal total = (grn.getTotalAmount() != null ? grn.getTotalAmount() : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal paid = (rawPaidAmount != null ? rawPaidAmount : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = total.subtract(paid).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        String paymentStatus;
        if (!GoodsReceivedNote.STATUS_CONFIRMED.equalsIgnoreCase(grn.getStatus())) {
            paymentStatus = "Draft";
        } else if (paid.compareTo(total) >= 0) {
            paymentStatus = "Paid";
        } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
            paymentStatus = "Partially Paid";
        } else {
            paymentStatus = "Unpaid";
        }

        return new GrnDto(
                grn.getId(),
                grn.getGrnNumber(),
                grn.getBranch() != null ? grn.getBranch().getId() : null,
                grn.getBranch() != null ? grn.getBranch().getBranchCode() : null,
                grn.getBranch() != null ? grn.getBranch().getBranchName() : null,
                grn.getSupplier() != null ? grn.getSupplier().getId() : null,
                grn.getSupplier() != null ? grn.getSupplier().getName() : null,
                grn.getSupplierInvoiceNumber(),
                grn.getReceivedDate(),
                grn.getStatus(),
                total,
                grn.getNotes(),
                hasAttachment,
                attachmentUrl,
                grn.getPostedAt(),
                grn.getPostedBy() != null ? grn.getPostedBy().getId() : null,
                grn.getPostedBy() != null ? grn.getPostedBy().getName() : null,
                grn.getCreatedBy() != null ? grn.getCreatedBy().getId() : null,
                grn.getCreatedBy() != null ? grn.getCreatedBy().getName() : null,
                grn.getVersion(),
                grn.getCreatedAt(),
                grn.getUpdatedAt(),
                itemDtos,
                batches,
                paid,
                outstanding,
                paymentStatus,
                payments
        );
    }
}
