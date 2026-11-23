package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.AchievementCategory;

import java.time.LocalDateTime;
import java.util.UUID;

/** Safe, self-contained view of a permanent unlock record. */
public record UnlockedAchievementResponse(
        UUID id,
        UUID achievementId,
        String code,
        String name,
        String description,
        String icon,
        AchievementCategory category,
        int xpReward,
        LocalDateTime unlockedAt
) {
}
