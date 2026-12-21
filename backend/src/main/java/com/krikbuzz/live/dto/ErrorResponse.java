package com.krikbuzz.live.dto;

import java.time.Instant;

/**
 * Consistent JSON error payload returned by exception handlers and security handlers.
 */
public record ErrorResponse(
        int status,
        String error,
        String message,
        Instant timestamp
) {
    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(status, error, message, Instant.now());
    }
}
