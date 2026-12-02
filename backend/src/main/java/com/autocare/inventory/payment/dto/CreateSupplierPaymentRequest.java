package com.autocare.inventory.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateSupplierPaymentRequest(
        @NotNull(message = "Payment date is required.")
        LocalDate paymentDate,

        @NotNull(message = "Payment amount is required.")
        @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero.")
        @Digits(integer = 10, fraction = 2, message = "Payment amount may have at most 10 integer digits and 2 decimal places.")
        BigDecimal amount,

        @NotBlank(message = "Please select a payment method.")
        @Pattern(
                regexp = "^(cash|bank_transfer|cheque|card)$",
                message = "Payment method must be cash, bank_transfer, cheque, or card."
        )
        String paymentMethod,

        @Size(max = 100, message = "Reference number must not exceed 100 characters.")
        String referenceNumber,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters.")
        String notes
) {
}
