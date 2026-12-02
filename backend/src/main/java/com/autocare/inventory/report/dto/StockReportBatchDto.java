package com.autocare.inventory.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StockReportBatchDto(
        Long id,
        String batchNumber,
        Long grnId,
        String grnNumber,
        String supplierName,
        LocalDate purchaseDate,
        BigDecimal receivedQuantity,
        BigDecimal freeQuantity,
        BigDecimal remainingQuantity,
        BigDecimal originalPurchaseUnitPrice,
        BigDecimal inventoryUnitCost,
        BigDecimal batchValue,
        String status
) {
}
