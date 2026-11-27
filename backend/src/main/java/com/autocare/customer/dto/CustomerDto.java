package com.autocare.customer.dto;

import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;

import java.time.Instant;

/**
 * Safe API projection for a Customer profile.
 */
public record CustomerDto(
        Long id,
        String customerName,
        String phone,
        String email,
        CustomerType customerType,
        String companyName,
        String registrationNumber,
        String taxNumber,
        String address,
        String notes,
        boolean smsConsent,
        CustomerStatus status,
        long vehicleCount,
        Instant createdAt,
        Instant updatedAt
) {
}
