package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;

import java.util.UUID;

/**
 * Sanitized user profile DTO. Never includes password hashes.
 */
public record UserResponse(
        UUID id,
        String email,
        String name,
        UserRole role
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole()
        );
    }
}
