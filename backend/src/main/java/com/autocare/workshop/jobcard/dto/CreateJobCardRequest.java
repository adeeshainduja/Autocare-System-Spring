package com.autocare.workshop.jobcard.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateJobCardRequest(
        @NotNull(message = "Please select a vehicle.")
        Long vehicleId,

        LocalDate jobDate,

        @NotNull(message = "Current mileage is required.")
        @Min(value = 0, message = "Current mileage cannot be negative.")
        Integer currentMileage,

        @Min(value = 0, message = "Next service mileage cannot be negative.")
        Integer nextServiceMileage,

        Long assignedToUserId,

        @Size(max = 150, message = "Driver name must not exceed 150 characters.")
        String driverName,

        @Size(max = 50, message = "Driver mobile must not exceed 50 characters.")
        String driverMobile,

        @Size(max = 1000, message = "Customer notes must not exceed 1000 characters.")
        String customerNotes,

        @Size(max = 1000, message = "Service notes must not exceed 1000 characters.")
        String serviceNotes,

        List<@Valid CarpetItemRequest> carpets
) {
}
