package com.autocare.inventory.grn.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateGrnItemRequest(
        @NotNull(message = "A product must be selected for every line item.")
        Long productId,

        @NotNull(message = "Purchased quantity is required.")
        @DecimalMin(value = "0.01", message = "Purchased quantity must be greater than zero.")
        @Digits(integer = 8, fraction = 2, message = "Purchased quantity may have at most 8 integer digits and 2 decimal places.")
        BigDecimal purchaseQuantity,

        @DecimalMin(value = "0.00", message = "Free quantity cannot be negative.")
        @Digits(integer = 8, fraction = 2, message = "Free quantity may have at most 8 integer digits and 2 decimal places.")
        BigDecimal freeQuantity,

        @NotNull(message = "Purchase unit price is required.")
        @DecimalMin(value = "0.00", message = "Purchase price cannot be negative.")
        @Digits(integer = 10, fraction = 2, message = "Purchase unit price may have at most 10 integer digits and 2 decimal places.")
        BigDecimal purchaseUnitPrice,

        @DecimalMin(value = "0.00", message = "Selling price snapshot cannot be negative.")
        @Digits(integer = 10, fraction = 2, message = "Selling price snapshot may have at most 10 integer digits and 2 decimal places.")
        BigDecimal sellingPriceSnapshot
) {
}
