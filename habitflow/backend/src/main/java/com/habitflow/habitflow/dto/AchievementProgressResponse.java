package com.habitflow.habitflow.dto;

import java.util.List;

/** Progress overview for the Achievements page. */
public record AchievementProgressResponse(
        String timezone,
        int totalAchievements,
        int unlockedAchievements,
        int inProgressAchievements,
        double overallProgressPercentage,
        int totalXp,
        int level,
        List<AchievementResponse> achievements,
        List<UnlockedAchievementResponse> recentUnlocks
) {
}
