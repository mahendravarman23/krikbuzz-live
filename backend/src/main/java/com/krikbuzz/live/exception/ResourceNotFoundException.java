package com.krikbuzz.live.exception;

/**
 * Thrown when a requested domain resource (such as a match ID) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
