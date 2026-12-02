package com.autocare.inventory.report.dto;

import java.math.BigDecimal;
import java.util.List;

public record StockReportPageResponse(
        Long branchId,
        String branchCode,
        String branchName,
        List<StockReportItemDto> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        long totalProducts,
        long lowStockCount,
        long outOfStockCount,
        BigDecimal totalInventoryValue
) {
}
