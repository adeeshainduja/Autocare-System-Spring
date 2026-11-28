package com.autocare.inventory.stock.dto;

import java.math.BigDecimal;

public record StockAvailabilityDto(
        Long productId,
        String productName,
        String productSku,
        Long branchId,
        String branchCode,
        String branchName,
        BigDecimal availableQuantity,
        String uom,
        String uomCode
) {
}
