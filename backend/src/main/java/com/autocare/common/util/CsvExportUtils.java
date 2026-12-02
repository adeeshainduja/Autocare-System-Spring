package com.autocare.common.util;

/**
 * Shared CSV formatting utility with formula-injection neutralization (=, +, -, @, tab, CR).
 */
public final class CsvExportUtils {

    private CsvExportUtils() {
    }

    public static String toCsvLine(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escapeCsvCell(fields[i]));
        }
        sb.append("\r\n");
        return sb.toString();
    }

    public static String escapeCsvCell(String rawValue) {
        String value = rawValue == null ? "" : rawValue;
        String safe = value;
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            String trimmedLeading = value.stripLeading();
            char firstNonSpace = trimmedLeading.isEmpty() ? '\0' : trimmedLeading.charAt(0);
            if (isFormulaTrigger(first) || isFormulaTrigger(firstNonSpace)) {
                safe = "'" + value;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static boolean isFormulaTrigger(char ch) {
        return ch == '=' || ch == '+' || ch == '-' || ch == '@' || ch == '\t' || ch == '\r';
    }
}
