package com.habitflow.habitflow.dto;

import java.util.List;
import java.util.UUID;

/** Current user's XP/level state plus enough detail for dashboard notifications. */
public record GamificationProfileResponse(
        UUID userId,
        int level,
        int totalXp,
        int currentLevelXp,
        int nextLevelXp,
        int xpToNextLevel,
        double progressToNextLevelPercentage,
        int unlockedAchievements,
        int totalAchievements,
        List<UnlockedAchievementResponse> recentUnlocks,
        String timezone
) {
}
