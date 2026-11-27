package com.autocare.company.dto;

import com.autocare.company.entity.PaymentTerms;
import com.autocare.customer.entity.CustomerStatus;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Validated request payload for registering a company customer and initializing its credit account.
 */
public record CreateCompanyRequest(
        @NotBlank(message = "Company Name is required.")
        @Size(max = 150, message = "Company Name must not exceed 150 characters.")
        String companyName,

        @Size(max = 100, message = "Registration Number must not exceed 100 characters.")
        String registrationNumber,

        @Size(max = 100, message = "Tax Number must not exceed 100 characters.")
        String taxNumber,

        @NotBlank(message = "Contact Person Name is required.")
        @Size(max = 150, message = "Contact Person Name must not exceed 150 characters.")
        String customerName,

        @NotBlank(message = "Phone number is required.")
        @Size(max = 50, message = "Phone number must not exceed 50 characters.")
        String phone,

        @Email(message = "Please enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @Size(max = 500, message = "Address must not exceed 500 characters.")
        String address,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters.")
        String notes,

        @NotNull(message = "Status must be either active or inactive.")
        CustomerStatus status,

        @DecimalMin(value = "0.00", message = "Credit limit cannot be negative.")
        @Digits(integer = 13, fraction = 2, message = "Credit limit must have at most 2 decimal places.")
        BigDecimal creditLimit,

        @NotNull(message = "Payment terms are required.")
        PaymentTerms paymentTerms,

        @Min(value = 1, message = "Custom payment terms must be at least 1 day.")
        @Max(value = 365, message = "Custom payment terms cannot exceed 365 days.")
        Integer customDays
) {
}
