package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.dto.StreakSummaryResponse;
import com.habitflow.habitflow.entity.Achievement;
import com.habitflow.habitflow.entity.AchievementCriteria;
import com.habitflow.habitflow.entity.GamificationProfile;
import com.habitflow.habitflow.entity.GoalStatus;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.entity.UserAchievement;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.AchievementRepository;
import com.habitflow.habitflow.repository.GamificationProfileRepository;
import com.habitflow.habitflow.repository.GoalRepository;
import com.habitflow.habitflow.repository.UserAchievementRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.service.NotificationService;
import com.habitflow.habitflow.service.StreakService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Evaluates real HabitLog and Goal activity, awards XP once per achievement, and keeps the
 * player's persistent profile in sync. Unlocks and XP are never revoked when activity is undone.
 */
@Service
public class AchievementEngine {

    private static final int CONSISTENCY_WINDOW_DAYS = 30;

    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final GamificationProfileRepository gamificationProfileRepository;
    private final UserRepository userRepository;
    private final GoalRepository goalRepository;
    private final StreakService streakService;
    private final NotificationService notificationService;
    private final Clock clock;
    private final TransactionTemplate requiresNewTemplate;

    public AchievementEngine(
            AchievementRepository achievementRepository,
            UserAchievementRepository userAchievementRepository,
            GamificationProfileRepository gamificationProfileRepository,
            UserRepository userRepository,
            GoalRepository goalRepository,
            StreakService streakService,
            NotificationService notificationService,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.achievementRepository = achievementRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.gamificationProfileRepository = gamificationProfileRepository;
        this.userRepository = userRepository;
        this.goalRepository = goalRepository;
        this.streakService = streakService;
        this.notificationService = notificationService;
        this.clock = clock;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public List<Achievement> evaluateAfterHabitCompletion(UUID userId) {
        return evaluateAll(userId);
    }

    @Transactional
    public List<Achievement> evaluateAfterHabitUndo(UUID userId) {
        return evaluateAll(userId);
    }

    @Transactional
    public List<Achievement> evaluateAfterGoalCompletion(UUID userId) {
        return evaluateAll(userId);
    }

    /** Creates a profile for legacy users; safe to call from read-oriented endpoints. */
    @Transactional
    public GamificationProfile ensureProfile(UUID userId) {
        return gamificationProfileRepository.findByUserId(userId).orElseGet(() -> createProfile(userId));
    }

    /** Live metrics used for progress cards; every value is derived from persisted activity. */
    @Transactional(readOnly = true)
    public Map<AchievementCriteria, Integer> currentMetrics(UUID userId) {
        StreakSummaryResponse streak = streakService.getSummary(userId);
        int completedGoals = goalRepository.findAllByUserIdAndStatus(userId, GoalStatus.COMPLETED).size();
        int maxInOneDay = streakService.getMaxCompletionsInOneDay(userId);
        int rollingConsistency = (int) Math.floor(
                streakService.getRollingConsistencyPercentage(userId, CONSISTENCY_WINDOW_DAYS)
        );

        Map<AchievementCriteria, Integer> metrics = new EnumMap<>(AchievementCriteria.class);
        metrics.put(AchievementCriteria.TOTAL_COMPLETIONS, streak.totalCompletions());
        metrics.put(AchievementCriteria.LONGEST_STREAK, streak.longestStreak());
        metrics.put(AchievementCriteria.COMPLETED_GOALS, completedGoals);
        metrics.put(AchievementCriteria.MAX_COMPLETIONS_IN_DAY, maxInOneDay);
        metrics.put(AchievementCriteria.ROLLING_CONSISTENCY, rollingConsistency);
        return metrics;
    }

    @Transactional
    public List<Achievement> evaluateAll(UUID userId) {
        GamificationProfile profile = lockOrCreateProfile(userId);
        LocalDateTime now = LocalDateTime.now(clock);
        Map<AchievementCriteria, Integer> metrics = currentMetrics(userId);
        Set<UUID> unlockedIds = userAchievementRepository.findAllByUserIdWithAchievement(userId)
                .stream()
                .map(unlock -> unlock.getAchievement().getId())
                .collect(Collectors.toSet());

        List<Achievement> newlyUnlocked = new ArrayList<>();
        for (Achievement achievement : achievementRepository.findAllByOrderBySortOrderAscNameAsc()) {
            if (unlockedIds.contains(achievement.getId())) {
                continue;
            }
            int live = Math.max(0, metrics.getOrDefault(achievement.getCriteria(), 0));
            if (live < achievement.getCriteriaTarget()) {
                continue;
            }

            if (!insertUnlock(userId, achievement, now)) {
                // A concurrent evaluation already recorded this unlock.
                continue;
            }
            unlockedIds.add(achievement.getId());
            profile.addXp(achievement.getXpReward());
            newlyUnlocked.add(achievement);
        }

        profile.setLevel(AchievementLevelRules.levelFor(profile.getTotalXp()));
        profile.setUnlockedAchievements(unlockedIds.size());
        profile.markEvaluated(now);
        gamificationProfileRepository.save(profile);
        notificationService.createAchievementNotifications(profile.getUser(), newlyUnlocked);
        return newlyUnlocked;
    }

    private GamificationProfile lockOrCreateProfile(UUID userId) {
        return gamificationProfileRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> {
                    GamificationProfile created = createProfile(userId);
                    return gamificationProfileRepository.findByUserIdForUpdate(userId).orElse(created);
                });
    }

    private GamificationProfile createProfile(UUID userId) {
        userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        try {
            // Insert in its own transaction and catch a unique-key race outside it, so the
            // surrounding evaluation transaction is not marked rollback-only by the failed insert.
            return requiresNewTemplate.execute(status -> gamificationProfileRepository.saveAndFlush(
                    new GamificationProfile(userRepository.getReferenceById(userId))
            ));
        } catch (DataIntegrityViolationException exception) {
            // Locking read sees the row committed by the winning instance.
            return gamificationProfileRepository.findByUserIdForUpdate(userId)
                    .orElseThrow(UnauthenticatedException::new);
        }
    }

    /** Returns true only when this evaluation is the one that inserted the unlock row. */
    private boolean insertUnlock(UUID userId, Achievement achievement, LocalDateTime now) {
        try {
            return Boolean.TRUE.equals(requiresNewTemplate.<Boolean>execute(status -> {
                userAchievementRepository.saveAndFlush(new UserAchievement(
                        userRepository.getReferenceById(userId),
                        achievementRepository.getReferenceById(achievement.getId()),
                        now
                ));
                return true;
            }));
        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }
}
