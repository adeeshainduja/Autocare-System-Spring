package com.autocare.company.entity;

import com.autocare.common.exception.ApiException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.http.HttpStatus;

/**
 * Supported payment term presets matching Laravel's CompanyVehicleController.
 */
public enum PaymentTerms {
    IMMEDIATE("immediate", 0, "Immediate Payment"),
    DAYS_7("7_days", 7, "7 Days"),
    DAYS_15("15_days", 15, "15 Days"),
    DAYS_30("30_days", 30, "30 Days"),
    CUSTOM("custom", -1, "Custom");

    private final String code;
    private final int defaultDays;
    private final String label;

    PaymentTerms(String code, int defaultDays, String label) {
        this.code = code;
        this.defaultDays = defaultDays;
        this.label = label;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public int resolveDays(Integer customDays) {
        if (this != CUSTOM) {
            return this.defaultDays;
        }
        if (customDays == null || customDays < 1 || customDays > 365) {
            throw new ApiException(
                    "Custom payment terms require a valid number of days between 1 and 365.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return customDays;
    }

    public static PaymentTerms fromDays(int days) {
        return switch (days) {
            case 0 -> IMMEDIATE;
            case 7 -> DAYS_7;
            case 15 -> DAYS_15;
            case 30 -> DAYS_30;
            default -> CUSTOM;
        };
    }

    public static String formatLabel(int days) {
        return switch (days) {
            case 0 -> IMMEDIATE.label;
            case 7 -> DAYS_7.label;
            case 15 -> DAYS_15.label;
            case 30 -> DAYS_30.label;
            default -> String.format("Custom (%d Days)", days);
        };
    }

    @JsonCreator
    public static PaymentTerms fromString(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String normalized = text.trim();
        for (PaymentTerms terms : PaymentTerms.values()) {
            if (terms.code.equalsIgnoreCase(normalized) || terms.name().equalsIgnoreCase(normalized)) {
                return terms;
            }
        }
        throw new IllegalArgumentException(
                "Payment terms must be one of: immediate, 7_days, 15_days, 30_days, custom."
        );
    }
}
