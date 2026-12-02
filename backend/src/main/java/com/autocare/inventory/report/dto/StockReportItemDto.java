package com.autocare.inventory.report.dto;

import java.math.BigDecimal;

public record StockReportItemDto(
        Long productId,
        String sku,
        String productName,
        String uomName,
        String uomCode,
        Long preferredSupplierId,
        String preferredSupplierName,
        BigDecimal minStock,
        BigDecimal maxStock,
        BigDecimal sellingPrice,
        BigDecimal availableStock,
        BigDecimal inventoryValue,
        long activeBatchCount,
        boolean lowStock,
        String stockStatus,
        boolean isActive
) {
}
