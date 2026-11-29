package com.autocare.inventory.stock.dto;

import com.autocare.inventory.stock.entity.StockMovement;

import java.math.BigDecimal;
import java.time.Instant;

public record StockMovementDto(
        Long id,
        Long branchId,
        String branchCode,
        String branchName,
        Long productId,
        String productName,
        String productSku,
        String uomCode,
        Long stockBatchId,
        String batchNumber,
        String movementType,
        BigDecimal quantity,
        BigDecimal unitCost,
        String referenceType,
        Long referenceId,
        Long reversedMovementId,
        String notes,
        Long createdById,
        String createdByName,
        Instant createdAt
) {
    public static StockMovementDto fromEntity(StockMovement m, boolean includeCosts) {
        return new StockMovementDto(
                m.getId(),
                m.getBranch() != null ? m.getBranch().getId() : null,
                m.getBranch() != null ? m.getBranch().getBranchCode() : null,
                m.getBranch() != null ? m.getBranch().getBranchName() : null,
                m.getProduct() != null ? m.getProduct().getId() : null,
                m.getProduct() != null ? m.getProduct().getName() : null,
                m.getProduct() != null ? m.getProduct().getSku() : null,
                m.getProduct() != null && m.getProduct().getUom() != null ? m.getProduct().getUom().getCode() : null,
                m.getStockBatch() != null ? m.getStockBatch().getId() : null,
                m.getStockBatch() != null ? m.getStockBatch().getBatchNumber() : null,
                m.getMovementType(),
                m.getQuantity(),
                includeCosts ? m.getUnitCost() : null,
                m.getReferenceType(),
                m.getReferenceId(),
                m.getReversedMovement() != null ? m.getReversedMovement().getId() : null,
                m.getNotes(),
                m.getCreatedBy() != null ? m.getCreatedBy().getId() : null,
                m.getCreatedBy() != null ? m.getCreatedBy().getName() : null,
                m.getCreatedAt()
        );
    }
}
