package com.habitflow.habitflow.dto;

/** Login payload: bearer token plus the authenticated user's public profile. */
public record LoginResponse(
        String accessToken,
        String tokenType,
        UserProfileResponse user
) {
}
