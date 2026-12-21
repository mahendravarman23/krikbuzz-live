package com.krikbuzz.live.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Public fan signup request payload. Role is never accepted from client input.
 */
public record SignupRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @NotBlank(message = "Password is required")
        String password,

        @NotBlank(message = "Name is required")
        @Size(max = 120, message = "Name must not exceed 120 characters")
        String name
) {
    public SignupRequest {
        email = email != null ? email.trim() : null;
        name = name != null ? name.trim() : null;
    }
}
