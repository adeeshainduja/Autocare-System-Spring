package com.autocare.inventory.report.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductPriceHistoryResponse(
        Long productId,
        String productName,
        String sku,
        BigDecimal currentSellingPrice,
        List<PriceHistoryEntryDto> history
) {
}
