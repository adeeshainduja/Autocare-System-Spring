package com.autocare.inventory.stock.dto;

import java.math.BigDecimal;
import java.util.List;

public record FifoAllocationDto(
        Long productId,
        Long branchId,
        BigDecimal totalQuantity,
        BigDecimal totalCost,
        List<BatchAllocation> batches
) {
    public record BatchAllocation(
            Long issueMovementId,
            Long batchId,
            String batchNumber,
            BigDecimal quantity,
            BigDecimal unitCost,
            BigDecimal lineCost,
            BigDecimal remainingInBatch
    ) {
    }

    public record ReversalItem(
            Long issueMovementId,
            BigDecimal quantity
    ) {
    }
}
