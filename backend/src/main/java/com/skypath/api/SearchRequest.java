package com.skypath.api;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Validated, normalised search parameters. Codes are upper-cased so {@code jfk} works. */
record SearchRequest(String origin, String destination, LocalDate date) {

    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");

    static SearchRequest parse(String rawOrigin, String rawDestination, String rawDate) {
        List<ApiError.FieldError> errors = new ArrayList<>();
        String origin = code(rawOrigin, "origin", errors);
        String destination = code(rawDestination, "destination", errors);
        LocalDate date = null;
        if (rawDate == null || rawDate.isBlank()) {
            errors.add(new ApiError.FieldError("date", "Date is required"));
        } else {
            try {
                date = LocalDate.parse(rawDate.trim());
            } catch (DateTimeParseException e) {
                errors.add(new ApiError.FieldError("date", "Date must be in YYYY-MM-DD format"));
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
        return new SearchRequest(origin, destination, date);
    }

    private static String code(String raw, String field, List<ApiError.FieldError> errors) {
        String label = field.substring(0, 1).toUpperCase(Locale.ROOT) + field.substring(1);
        if (raw == null || raw.isBlank()) {
            errors.add(new ApiError.FieldError(field, label + " is required"));
            return null;
        }
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (!IATA.matcher(code).matches()) {
            errors.add(new ApiError.FieldError(field, label + " must be a 3-letter IATA airport code"));
            return null;
        }
        return code;
    }
}
