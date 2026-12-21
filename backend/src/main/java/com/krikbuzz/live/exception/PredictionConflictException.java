package com.krikbuzz.live.exception;

/**
 * Thrown when a prediction conflicts with over state, cycle state, or uniqueness constraints.
 */
public class PredictionConflictException extends RuntimeException {
    public PredictionConflictException(String message) {
        super(message);
    }
}
