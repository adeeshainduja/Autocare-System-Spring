package com.autocare.masterdata.service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record UpdateServiceVehiclePricesRequest(
        @NotNull(message = "Prices list is required.")
        @Valid
        List<PriceEntry> prices
) {
    public record PriceEntry(
            @NotNull(message = "Vehicle type ID is required.")
            Long vehicleTypeId,
            @DecimalMin(value = "0.00", message = "Service price must be zero or greater.")
            BigDecimal servicePrice,
            @DecimalMin(value = "0.00", message = "Service cost must be zero or greater.")
            BigDecimal serviceCost
    ) {
    }
}
