package com.autocare.customer.dto;

import com.autocare.customer.entity.CustomerStatus;
import com.autocare.customer.entity.CustomerType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for registering a new customer.
 */
public record CreateCustomerRequest(
        @NotBlank(message = "Customer Name is required.")
        @Size(max = 150, message = "Customer Name must not exceed 150 characters.")
        String customerName,

        @NotBlank(message = "Phone number is required.")
        @Size(max = 50, message = "Phone number must not exceed 50 characters.")
        String phone,

        @Email(message = "Please enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        CustomerType customerType,

        @Size(max = 150, message = "Company Name must not exceed 150 characters.")
        String companyName,

        @Size(max = 100, message = "Registration Number must not exceed 100 characters.")
        String registrationNumber,

        @Size(max = 100, message = "Tax Number must not exceed 100 characters.")
        String taxNumber,

        @Size(max = 500, message = "Address must not exceed 500 characters.")
        String address,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters.")
        String notes,

        Boolean smsConsent,

        CustomerStatus status
) {
}
