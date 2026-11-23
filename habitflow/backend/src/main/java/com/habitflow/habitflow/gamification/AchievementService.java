package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.dto.AchievementProgressResponse;
import com.habitflow.habitflow.dto.AchievementResponse;
import com.habitflow.habitflow.dto.UnlockedAchievementResponse;
import com.habitflow.habitflow.entity.AchievementCriteria;
import com.habitflow.habitflow.entity.GamificationProfile;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.AchievementRepository;
import com.habitflow.habitflow.repository.UserAchievementRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-side achievement views. Progress always comes from live activity, not submitted values. */
@Service
@Transactional
public class AchievementService {

    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final UserRepository userRepository;
    private final AchievementEngine achievementEngine;

    public AchievementService(
            AchievementRepository achievementRepository,
            UserAchievementRepository userAchievementRepository,
            UserRepository userRepository,
            AchievementEngine achievementEngine
    ) {
        this.achievementRepository = achievementRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.userRepository = userRepository;
        this.achievementEngine = achievementEngine;
    }

    public List<AchievementResponse> list(UUID userId) {
        backfillIfNeeded(userId);
        return buildAchievements(userId);
    }

    public List<UnlockedAchievementResponse> unlocked(UUID userId) {
        backfillIfNeeded(userId);
        return userAchievementRepository.findRecentByUserId(userId).stream()
                .map(AchievementMapper::toUnlocked)
                .toList();
    }

    public AchievementProgressResponse progress(UUID userId) {
        backfillIfNeeded(userId);
        GamificationProfile profile = achievementEngine.ensureProfile(userId);
        List<AchievementResponse> achievements = buildAchievements(userId);
        long unlocked = achievements.stream().filter(AchievementResponse::unlocked).count();
        long inProgress = achievements.stream()
                .filter(achievement -> !achievement.unlocked() && achievement.currentProgress() > 0)
                .count();
        double overall = achievements.isEmpty()
                ? 0.0
                : achievements.stream()
                        .mapToDouble(AchievementResponse::progressPercentage)
                        .average()
                        .orElse(0.0);

        return new AchievementProgressResponse(
                userRepository.findById(userId).orElseThrow(UnauthenticatedException::new).getTimezone(),
                achievements.size(),
                (int) unlocked,
                (int) inProgress,
                overall,
                profile.getTotalXp(),
                profile.getLevel(),
                achievements,
                unlocked(userId)
        );
    }

    private void backfillIfNeeded(UUID userId) {
        if (achievementEngine.ensureProfile(userId).getLastEvaluatedAt() == null) {
            achievementEngine.evaluateAll(userId);
        }
    }

    private List<AchievementResponse> buildAchievements(UUID userId) {
        Map<AchievementCriteria, Integer> metrics = achievementEngine.currentMetrics(userId);
        Map<UUID, LocalDateTime> unlocks = new LinkedHashMap<>();
        for (var unlock : userAchievementRepository.findAllByUserIdWithAchievement(userId)) {
            unlocks.put(unlock.getAchievement().getId(), unlock.getUnlockedAt());
        }

        return achievementRepository.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(achievement -> {
                    LocalDateTime unlockedAt = unlocks.get(achievement.getId());
                    return AchievementMapper.toResponse(
                            achievement,
                            unlockedAt != null,
                            unlockedAt,
                            metrics
                    );
                })
                .toList();
    }
}
