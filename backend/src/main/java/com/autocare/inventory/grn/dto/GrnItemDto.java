package com.autocare.inventory.grn.dto;

import com.autocare.inventory.grn.entity.GoodsReceivedNoteItem;
import com.autocare.inventory.grn.service.GrnQuantityValidator;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;

import java.math.BigDecimal;

public record GrnItemDto(
        Long id,
        Long productId,
        String productName,
        String productSku,
        Long uomId,
        String uomName,
        String uomCode,
        boolean allowsFractionalQuantity,
        BigDecimal purchaseQuantity,
        BigDecimal freeQuantity,
        BigDecimal purchaseUnitPrice,
        BigDecimal sellingPriceSnapshot,
        BigDecimal lineTotal
) {
    public static GrnItemDto fromEntity(GoodsReceivedNoteItem item) {
        Product product = item.getProduct();
        UnitOfMeasurement uom = product != null ? product.getUom() : null;
        return new GrnItemDto(
                item.getId(),
                product != null ? product.getId() : null,
                product != null ? product.getName() : null,
                product != null ? product.getSku() : null,
                uom != null ? uom.getId() : null,
                uom != null ? uom.getName() : null,
                uom != null ? uom.getCode() : null,
                GrnQuantityValidator.allowsFractional(uom),
                item.getPurchaseQuantity(),
                item.getFreeQuantity(),
                item.getPurchaseUnitPrice(),
                item.getSellingPriceSnapshot(),
                item.getLineTotal()
        );
    }
}
