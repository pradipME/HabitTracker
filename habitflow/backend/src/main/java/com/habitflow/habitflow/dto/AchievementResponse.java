package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.AchievementCategory;
import com.habitflow.habitflow.entity.AchievementCriteria;

import java.time.LocalDateTime;
import java.util.UUID;

/** Achievement definition combined with the requesting user's live progress. */
public record AchievementResponse(
        UUID id,
        String code,
        String name,
        String description,
        String icon,
        AchievementCategory category,
        int xpReward,
        AchievementCriteria criteria,
        int criteriaTarget,
        String criteriaDescription,
        int sortOrder,
        boolean unlocked,
        LocalDateTime unlockedAt,
        int currentProgress,
        double progressPercentage,
        int remaining
) {
}
