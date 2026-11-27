package com.autocare.masterdata.service.dto;

import com.autocare.masterdata.service.entity.ServiceStatus;

import java.time.Instant;

/**
 * Safe API projection for a workshop service catalog entry.
 */
public record ServiceDto(
        Long id,
        String code,
        String name,
        String description,
        ServiceStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
