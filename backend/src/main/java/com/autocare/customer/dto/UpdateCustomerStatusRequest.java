package com.autocare.customer.dto;

import com.autocare.customer.entity.CustomerStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Validated request payload for updating a customer's active/inactive status.
 */
public record UpdateCustomerStatusRequest(
        @NotNull(message = "Customer status must be either active or inactive.")
        CustomerStatus status
) {
}
