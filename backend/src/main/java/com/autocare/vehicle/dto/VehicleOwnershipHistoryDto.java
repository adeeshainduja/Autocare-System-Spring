package com.autocare.vehicle.dto;

import java.time.Instant;

/**
 * Immutable audit history projection for a vehicle ownership transfer.
 */
public record VehicleOwnershipHistoryDto(
        Long id,
        Long vehicleId,
        Long previousCustomerId,
        String previousOwnerName,
        Long newCustomerId,
        String newOwnerName,
        Long transferredById,
        String transferredByName,
        String reason,
        Instant transferredAt
) {
}
