package com.autocare.masterdata.carpetcategory.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Operational status for shared Carpet Categories.
 */
public enum CarpetCategoryStatus {
    ACTIVE("active"),
    INACTIVE("inactive");

    private final String value;

    CarpetCategoryStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static CarpetCategoryStatus fromString(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String normalized = text.trim();
        for (CarpetCategoryStatus status : CarpetCategoryStatus.values()) {
            if (status.value.equalsIgnoreCase(normalized) || status.name().equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Carpet category status must be either active or inactive.");
    }
}
