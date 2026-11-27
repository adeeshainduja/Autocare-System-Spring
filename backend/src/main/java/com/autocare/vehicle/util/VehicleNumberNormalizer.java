package com.autocare.vehicle.util;

import com.autocare.common.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Utility for normalizing vehicle registration numbers consistently across
 * creation, update, and lookup operations.
 * Matches Laravel Vehicle::normalizeNumber(): strips non-alphanumeric characters
 * and converts remaining letters to uppercase.
 */
public final class VehicleNumberNormalizer {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^A-Za-z0-9]");

    private VehicleNumberNormalizer() {
    }

    public static String normalize(String rawNumber) {
        if (rawNumber == null) {
            return "";
        }
        return NON_ALPHANUMERIC.matcher(rawNumber).replaceAll("").toUpperCase(Locale.ROOT);
    }

    public static String normalizeRequired(String rawNumber) {
        String normalized = normalize(rawNumber);
        if (normalized.isEmpty()) {
            throw new ApiException(
                    "Vehicle registration number must contain at least one letter or digit.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return normalized;
    }
}
