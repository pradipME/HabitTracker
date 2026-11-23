package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.dto.AchievementResponse;
import com.habitflow.habitflow.dto.UnlockedAchievementResponse;
import com.habitflow.habitflow.entity.Achievement;
import com.habitflow.habitflow.entity.AchievementCriteria;
import com.habitflow.habitflow.entity.UserAchievement;

import java.time.LocalDateTime;
import java.util.Map;

/** Maps persisted achievement definitions and unlocks into stable API shapes. */
public final class AchievementMapper {

    private AchievementMapper() {
    }

    public static AchievementResponse toResponse(
            Achievement achievement,
            boolean unlocked,
            LocalDateTime unlockedAt,
            Map<AchievementCriteria, Integer> metrics
    ) {
        int target = Math.max(1, achievement.getCriteriaTarget());
        int live = Math.max(0, metrics.getOrDefault(achievement.getCriteria(), 0));
        // Unlocked cards stay complete even if the live metric later drops after an undo.
        int current = unlocked ? target : Math.min(target, live);
        double percentage = Math.min(100.0, current * 100.0 / target);
        return new AchievementResponse(
                achievement.getId(),
                achievement.getCode(),
                achievement.getName(),
                achievement.getDescription(),
                achievement.getIcon(),
                achievement.getCategory(),
                achievement.getXpReward(),
                achievement.getCriteria(),
                achievement.getCriteriaTarget(),
                achievement.getCriteriaDescription(),
                achievement.getSortOrder(),
                unlocked,
                unlockedAt,
                current,
                percentage,
                unlocked ? 0 : Math.max(0, target - current)
        );
    }

    public static UnlockedAchievementResponse toUnlocked(UserAchievement unlock) {
        Achievement achievement = unlock.getAchievement();
        return new UnlockedAchievementResponse(
                unlock.getId(),
                achievement.getId(),
                achievement.getCode(),
                achievement.getName(),
                achievement.getDescription(),
                achievement.getIcon(),
                achievement.getCategory(),
                achievement.getXpReward(),
                unlock.getUnlockedAt()
        );
    }
}
