package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.User;

import java.time.LocalDateTime;
import java.util.UUID;

/** Public account shape returned by the auth and profile APIs. Never exposes the password hash. */
public record UserProfileResponse(
        UUID id,
        String fullName,
        String email,
        LocalDateTime createdAt,
        String avatarUrl,
        String timezone
) {
    /** Backwards-compatible constructor for tests and callers that need the core profile only. */
    public UserProfileResponse(UUID id, String fullName, String email, LocalDateTime createdAt) {
        this(id, fullName, email, createdAt, null, "UTC");
    }

    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCreatedAt(),
                user.getAvatarUrl(),
                user.getTimezone()
        );
    }
}
