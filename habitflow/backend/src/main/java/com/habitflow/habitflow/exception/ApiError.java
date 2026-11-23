package com.habitflow.habitflow.exception;

import java.util.Map;

/** Structured error payload returned for every failed API request. */
public record ApiError(
        int status,
        String message,
        String detail,
        String path,
        Map<String, String> fieldErrors
) {

    public static ApiError of(int status, String message) {
        return new ApiError(status, message, null, null, Map.of());
    }

    public static ApiError of(int status, String message, String detail, String path) {
        return new ApiError(status, message, detail, path, Map.of());
    }

    public static ApiError of(
            int status,
            String message,
            String detail,
            String path,
            Map<String, String> fieldErrors
    ) {
        return new ApiError(status, message, detail, path, fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors));
    }
}
