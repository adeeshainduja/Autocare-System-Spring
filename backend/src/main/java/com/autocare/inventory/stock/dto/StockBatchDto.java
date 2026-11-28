package com.autocare.inventory.stock.dto;

import com.autocare.inventory.stock.entity.StockBatch;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record StockBatchDto(
        Long id,
        String batchNumber,
        Long branchId,
        String branchCode,
        String branchName,
        Long grnId,
        String grnNumber,
        Long grnItemId,
        Long productId,
        String productName,
        String productSku,
        String uomName,
        String uomCode,
        Long supplierId,
        String supplierName,
        LocalDate purchaseDate,
        String supplierLotNumber,
        BigDecimal receivedQuantity,
        BigDecimal freeQuantity,
        BigDecimal remainingQuantity,
        BigDecimal originalPurchaseUnitPrice,
        BigDecimal inventoryUnitCost,
        BigDecimal sellingPriceAtReceipt,
        String status,
        Instant createdAt
) {
    public static StockBatchDto fromEntity(StockBatch batch, boolean includeCosts) {
        return new StockBatchDto(
                batch.getId(),
                batch.getBatchNumber(),
                batch.getBranch() != null ? batch.getBranch().getId() : null,
                batch.getBranch() != null ? batch.getBranch().getBranchCode() : null,
                batch.getBranch() != null ? batch.getBranch().getBranchName() : null,
                batch.getGrn() != null ? batch.getGrn().getId() : null,
                batch.getGrn() != null ? batch.getGrn().getGrnNumber() : null,
                batch.getGrnItem() != null ? batch.getGrnItem().getId() : null,
                batch.getProduct() != null ? batch.getProduct().getId() : null,
                batch.getProduct() != null ? batch.getProduct().getName() : null,
                batch.getProduct() != null ? batch.getProduct().getSku() : null,
                batch.getProduct() != null && batch.getProduct().getUom() != null ? batch.getProduct().getUom().getName() : null,
                batch.getProduct() != null && batch.getProduct().getUom() != null ? batch.getProduct().getUom().getCode() : null,
                batch.getSupplier() != null ? batch.getSupplier().getId() : null,
                batch.getSupplier() != null ? batch.getSupplier().getName() : null,
                batch.getPurchaseDate(),
                batch.getSupplierLotNumber(),
                batch.getReceivedQuantity(),
                batch.getFreeQuantity(),
                batch.getRemainingQuantity(),
                includeCosts ? batch.getOriginalPurchaseUnitPrice() : null,
                includeCosts ? batch.getInventoryUnitCost() : null,
                batch.getSellingPriceAtReceipt(),
                batch.getStatus(),
                batch.getCreatedAt()
        );
    }
}
