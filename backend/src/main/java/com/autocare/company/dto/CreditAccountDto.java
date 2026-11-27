package com.autocare.company.dto;

import com.autocare.company.entity.CreditAccountStatus;
import com.autocare.company.entity.PaymentTerms;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Safe API projection for a company's credit account configuration.
 * Note: Outstanding balances and available credit will be calculated once
 * the Billing/Invoice module is implemented.
 */
public record CreditAccountDto(
        Long id,
        Long customerId,
        BigDecimal creditLimit,
        Integer paymentTermsDays,
        PaymentTerms paymentTermsCode,
        String paymentTermsLabel,
        BigDecimal openingBalance,
        CreditAccountStatus status,
        String notes,
        Long createdById,
        Instant createdAt,
        Instant updatedAt
) {
}
