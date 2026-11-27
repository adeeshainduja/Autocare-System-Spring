package com.autocare.company.dto;

import com.autocare.company.entity.CreditAccountStatus;
import com.autocare.company.entity.PaymentTerms;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Validated request payload for Admin-only credit account configuration updates.
 */
public record UpdateCreditAccountRequest(
        @NotNull(message = "Credit limit is required.")
        @DecimalMin(value = "0.00", message = "Credit limit cannot be negative.")
        @Digits(integer = 13, fraction = 2, message = "Credit limit must have at most 2 decimal places.")
        BigDecimal creditLimit,

        @NotNull(message = "Payment terms are required.")
        PaymentTerms paymentTerms,

        @Min(value = 1, message = "Custom payment terms must be at least 1 day.")
        @Max(value = 365, message = "Custom payment terms cannot exceed 365 days.")
        Integer customDays,

        @NotNull(message = "Credit account status is required.")
        CreditAccountStatus status,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters.")
        String notes
) {
}
