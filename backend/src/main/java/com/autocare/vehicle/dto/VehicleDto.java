package com.autocare.vehicle.dto;

import com.autocare.customer.entity.CustomerType;
import com.autocare.masterdata.vehicletype.entity.VehicleTypeStatus;

import java.time.Instant;

/**
 * Safe API projection for a registered Vehicle and its owner/type summary.
 */
public record VehicleDto(
        Long id,
        Long customerId,
        String customerName,
        CustomerType customerType,
        String companyName,
        Long vehicleTypeId,
        String vehicleTypeName,
        VehicleTypeStatus vehicleTypeStatus,
        String vehicleNumber,
        String vehicleNumberNormalized,
        String makeModel,
        String brand,
        String model,
        String yearOfManufacture,
        String color,
        String chassisNumber,
        String engineNumber,
        String driverName,
        String driverMobile,
        Integer currentMileage,
        Integer nextServiceMileage,
        String notes,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
