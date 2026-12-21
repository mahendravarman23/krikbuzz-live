package com.krikbuzz.live.exception;

/**
 * Thrown when login credentials are invalid. Uses generic messaging to prevent account enumeration.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
