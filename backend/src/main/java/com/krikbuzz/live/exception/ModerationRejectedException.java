package com.krikbuzz.live.exception;

/**
 * Thrown when a chat message is disallowed by AI community moderation (HTTP 422).
 */
public class ModerationRejectedException extends RuntimeException {
    public ModerationRejectedException(String message) {
        super(message);
    }
}
