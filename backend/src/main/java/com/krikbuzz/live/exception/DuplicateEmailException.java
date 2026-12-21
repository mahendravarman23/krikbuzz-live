package com.krikbuzz.live.exception;

/**
 * Thrown when an account registration attempts to reuse an existing email address.
 */
public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException(String message) {
        super(message);
    }
}
