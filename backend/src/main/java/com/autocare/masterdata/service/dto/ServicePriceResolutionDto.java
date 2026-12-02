package com.autocare.masterdata.service.dto;

import java.math.BigDecimal;

/**
 * Resolved pricing for a specific service and vehicle type (used during Job Card service selection).
 */
public record ServicePriceResolutionDto(
        Long serviceId,
        String serviceCode,
        String serviceName,
        Long vehicleTypeId,
        String vehicleTypeName,
        boolean configured,
        BigDecimal price,
        String message
) {
}
