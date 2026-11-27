package com.autocare.vehicle.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated request payload for updating permitted vehicle details.
 * Intentionally excludes customerId so ownership transfers must go through the dedicated transfer workflow.
 */
public record UpdateVehicleRequest(
        @NotNull(message = "Vehicle Type is required.")
        Long vehicleTypeId,

        @NotBlank(message = "Vehicle Registration Number is required.")
        @Size(max = 50, message = "Vehicle Number must not exceed 50 characters.")
        String vehicleNumber,

        @Size(max = 100, message = "Make/Model must not exceed 100 characters.")
        String makeModel,

        @Size(max = 100, message = "Brand must not exceed 100 characters.")
        String brand,

        @Size(max = 100, message = "Model must not exceed 100 characters.")
        String model,

        @Size(max = 10, message = "Year of Manufacture must not exceed 10 characters.")
        String yearOfManufacture,

        @Size(max = 50, message = "Color must not exceed 50 characters.")
        String color,

        @Size(max = 100, message = "Chassis Number must not exceed 100 characters.")
        String chassisNumber,

        @Size(max = 100, message = "Engine Number must not exceed 100 characters.")
        String engineNumber,

        @Size(max = 150, message = "Driver Name must not exceed 150 characters.")
        String driverName,

        @Size(max = 50, message = "Driver Mobile must not exceed 50 characters.")
        String driverMobile,

        @Min(value = 0, message = "Current mileage cannot be negative.")
        Integer currentMileage,

        @Min(value = 0, message = "Next service mileage cannot be negative.")
        Integer nextServiceMileage,

        @Size(max = 2000, message = "Notes must not exceed 2000 characters.")
        String notes,

        @Min(value = 0, message = "Expected version cannot be negative.")
        Long expectedVersion
) {
    public UpdateVehicleRequest(
            Long vehicleTypeId,
            String vehicleNumber,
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
            String notes
    ) {
        this(vehicleTypeId, vehicleNumber, makeModel, brand, model, yearOfManufacture,
                color, chassisNumber, engineNumber, driverName, driverMobile,
                currentMileage, nextServiceMileage, notes, null);
    }
}
