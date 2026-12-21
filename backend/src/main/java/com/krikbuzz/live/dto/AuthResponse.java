package com.krikbuzz.live.dto;

/**
 * Authentication response returned on signup and login.
 */
public record AuthResponse(
        String token,
        UserResponse user
) {
}
