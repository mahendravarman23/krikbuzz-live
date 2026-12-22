package com.krikbuzz.live.exception;

/**
 * Thrown when the external AI moderation/generation provider is unavailable or returns an invalid response.
 */
public class AiServiceUnavailableException extends RuntimeException {
    public AiServiceUnavailableException(String message) {
        super(message);
    }

    public AiServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
