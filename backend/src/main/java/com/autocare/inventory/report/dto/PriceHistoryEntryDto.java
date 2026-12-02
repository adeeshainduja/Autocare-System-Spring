package com.autocare.inventory.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PriceHistoryEntryDto(
        Long batchId,
        String batchNumber,
        LocalDate purchaseDate,
        Long grnId,
        String grnNumber,
        String supplierName,
        BigDecimal purchasePrice,
        BigDecimal effectiveUnitCost,
        BigDecimal receivedQuantity,
        BigDecimal sellingPriceAtReceipt
) {
}
