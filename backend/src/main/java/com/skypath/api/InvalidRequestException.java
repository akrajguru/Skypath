package com.skypath.api;

import java.util.List;

/** Request parameters failed syntactic validation; carries every problem found, not just the first. */
class InvalidRequestException extends RuntimeException {

    private final List<ApiError.FieldError> fieldErrors;

    InvalidRequestException(List<ApiError.FieldError> fieldErrors) {
        super("Invalid search request");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    List<ApiError.FieldError> fieldErrors() {
        return fieldErrors;
    }
}
