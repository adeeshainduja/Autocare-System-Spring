package com.autocare.vehicle.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for transferring vehicle ownership to an eligible company.
 * Includes expectedCurrentCustomerId and expectedVersion for optimistic concurrency control.
 */
public record TransferVehicleOwnershipRequest(
        @NotNull(message = "Target company customer ID is required.")
        Long targetCustomerId,

        @NotNull(message = "Expected current owner ID is required.")
        Long expectedCurrentCustomerId,

        @NotNull(message = "Expected vehicle version is required.")
        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion,

        @NotBlank(message = "Transfer reason is required.")
        @Size(max = 500, message = "Transfer reason must not exceed 500 characters.")
        String reason
) {
}
