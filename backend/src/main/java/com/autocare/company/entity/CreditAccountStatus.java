package com.autocare.company.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Operational status for a company customer's credit account.
 */
public enum CreditAccountStatus {
    ACTIVE("active"),
    SUSPENDED("suspended"),
    CLOSED("closed");

    private final String value;

    CreditAccountStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static CreditAccountStatus fromString(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String normalized = text.trim();
        for (CreditAccountStatus status : CreditAccountStatus.values()) {
            if (status.value.equalsIgnoreCase(normalized) || status.name().equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Credit account status must be active, suspended, or closed.");
    }
}
