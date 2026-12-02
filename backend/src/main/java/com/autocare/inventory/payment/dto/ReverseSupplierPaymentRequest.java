package com.autocare.inventory.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReverseSupplierPaymentRequest(
        @NotBlank(message = "Reversal reason is required.")
        @Size(max = 500, message = "Reversal reason must not exceed 500 characters.")
        String reversalReason,

        Long expectedVersion
) {
    public ReverseSupplierPaymentRequest(String reversalReason) {
        this(reversalReason, null);
    }
}
