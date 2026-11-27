package com.autocare.masterdata.vehicletype.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Operational status for Vehicle Types.
 */
public enum VehicleTypeStatus {
    ACTIVE("active"),
    INACTIVE("inactive");

    private final String value;

    VehicleTypeStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static VehicleTypeStatus fromString(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String normalized = text.trim();
        for (VehicleTypeStatus status : VehicleTypeStatus.values()) {
            if (status.value.equalsIgnoreCase(normalized) || status.name().equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Vehicle type status must be either active or inactive.");
    }
}
