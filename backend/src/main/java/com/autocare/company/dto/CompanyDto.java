package com.autocare.company.dto;

import com.autocare.customer.entity.CustomerStatus;

import java.time.Instant;

/**
 * Safe API projection for a Company Customer and its Credit Account configuration.
 */
public record CompanyDto(
        Long id,
        String companyName,
        String registrationNumber,
        String taxNumber,
        String customerName,
        String phone,
        String email,
        String address,
        String notes,
        CustomerStatus status,
        long vehicleCount,
        CreditAccountDto creditAccount,
        Instant createdAt,
        Instant updatedAt
) {
}
