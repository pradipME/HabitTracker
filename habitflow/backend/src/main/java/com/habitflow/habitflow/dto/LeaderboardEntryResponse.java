package com.habitflow.habitflow.dto;

import java.util.UUID;

/** Public-only leaderboard row. Never contains email, timezone, or other private profile data. */
public record LeaderboardEntryResponse(
        int rank,
        UUID userId,
        String displayName,
        String avatarUrl,
        int level,
        int totalXp,
        int unlockedAchievements
) {
}
