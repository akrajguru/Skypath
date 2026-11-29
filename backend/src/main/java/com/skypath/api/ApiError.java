package com.skypath.api;

import java.util.List;

/**
 * Uniform error body. {@code code} is machine-readable (the frontend switches on it);
 * {@code fieldErrors} lets the form highlight the offending input.
 */
public record ApiError(int status, String code, String message, List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
