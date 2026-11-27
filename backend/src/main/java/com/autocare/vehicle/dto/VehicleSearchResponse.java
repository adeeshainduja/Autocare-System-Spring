package com.autocare.vehicle.dto;

/**
 * Response payload for normalized vehicle registration number lookup.
 */
public record VehicleSearchResponse(
        boolean exists,
        String normalized,
        String message,
        VehicleDto vehicle
) {
}
