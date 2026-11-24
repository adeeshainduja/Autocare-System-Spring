package com.autocare.health.dto;

/**
 * Health check response DTO.
 * Exposes only high-level status without leaking internal configuration or infrastructure details.
 */
public record HealthResponse(
        String status,
        String application
) {
}
