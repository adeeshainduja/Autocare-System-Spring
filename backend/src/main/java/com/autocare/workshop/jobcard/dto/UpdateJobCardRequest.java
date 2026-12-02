package com.autocare.workshop.jobcard.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateJobCardRequest(
        Long expectedVersion,

        Long assignedToUserId,

        @Min(value = 0, message = "Current mileage cannot be negative.")
        Integer currentMileage,

        @Min(value = 0, message = "Next service mileage cannot be negative.")
        Integer nextServiceMileage,

        @Size(max = 150, message = "Driver name must not exceed 150 characters.")
        String driverName,

        @Size(max = 50, message = "Driver mobile must not exceed 50 characters.")
        String driverMobile,

        @Size(max = 1000, message = "Customer notes must not exceed 1000 characters.")
        String customerNotes,

        @Size(max = 1000, message = "Service notes must not exceed 1000 characters.")
        String serviceNotes
) {
}
