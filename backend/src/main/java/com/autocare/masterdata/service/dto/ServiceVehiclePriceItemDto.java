package com.autocare.masterdata.service.dto;

import java.math.BigDecimal;

/**
 * Vehicle-type-specific pricing row for a service.
 * Note: serviceCost is only populated for Administrators.
 */
public record ServiceVehiclePriceItemDto(
        Long vehicleTypeId,
        String vehicleTypeName,
        String vehicleTypeStatus,
        BigDecimal servicePrice,
        BigDecimal serviceCost,
        boolean configured
) {
}
