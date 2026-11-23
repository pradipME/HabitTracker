package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.NotificationResponse;
import com.habitflow.habitflow.entity.Achievement;
import com.habitflow.habitflow.entity.Goal;
import com.habitflow.habitflow.entity.Notification;
import com.habitflow.habitflow.entity.NotificationType;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.entity.UserSettings;
import com.habitflow.habitflow.exception.NotificationNotFoundException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.NotificationRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.repository.UserSettingsRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Database-backed notification inbox and automatic notification creation for Phase 11–12 hooks. */
@Service
public class NotificationService {

    private static final int MAX_LIST_SIZE = 200;

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryService deliveryService;
    private final UserRepository userRepository;
    private final UserSettingsRepository settingsRepository;
    private final Clock clock;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationDeliveryService deliveryService,
            UserRepository userRepository,
            UserSettingsRepository settingsRepository,
            Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.deliveryService = deliveryService;
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(UUID userId, int requestedLimit) {
        int limit = Math.max(1, Math.min(MAX_LIST_SIZE, requestedLimit));
        return notificationRepository
                .findAllByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, limit))
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        Notification notification = requireOwned(userId, notificationId);
        notification.markRead(LocalDateTime.now(clock));
        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllRead(UUID userId) {
        List<Notification> unread = notificationRepository.findAllByUserIdAndReadFalse(userId);
        LocalDateTime now = LocalDateTime.now(clock);
        unread.forEach(notification -> notification.markRead(now));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    @Transactional
    public void delete(UUID userId, UUID notificationId) {
        notificationRepository.delete(requireOwned(userId, notificationId));
    }

    /**
     * Creates a notification only when preferences allow the type and the dedupe key is new.
     * Returns null when the notification was intentionally skipped.
     */
    @Transactional
    public Notification create(
            UUID userId,
            NotificationType type,
            String title,
            String message,
            String dedupeKey,
            String relatedId,
            LocalDateTime scheduledFor
    ) {
        if (!isTypeEnabled(userId, type)) {
            return null;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Notification notification = new Notification(user, title, message, type, now);
        boolean reserved = deliveryService.reserve(
                userId, notification.getId(), type, relatedId, dedupeKey, scheduledFor, now
        );
        if (!reserved) {
            return null;
        }
        return notificationRepository.save(notification);
    }

    /** Called by the Phase 12 achievement engine for each newly unlocked achievement. */
    @Transactional
    public void createAchievementNotifications(User user, Collection<Achievement> achievements) {
        for (Achievement achievement : achievements) {
            create(
                    user.getId(),
                    NotificationType.ACHIEVEMENT_UNLOCKED,
                    "Achievement unlocked",
                    achievement.getName() + " — +" + achievement.getXpReward() + " XP",
                    "ACHIEVEMENT:" + user.getId() + ":" + achievement.getId(),
                    achievement.getId().toString(),
                    null
            );
        }
    }

    /** Called by the Phase 11 goal engine when a goal first reaches its target. */
    @Transactional
    public void createGoalCompletedNotifications(UUID userId, Collection<Goal> goals) {
        for (Goal goal : goals) {
            create(
                    userId,
                    NotificationType.GOAL_COMPLETED,
                    "Goal completed",
                    "You reached your goal: " + goal.getTitle() + ".",
                    "GOAL_COMPLETED:" + userId + ":" + goal.getId(),
                    goal.getId().toString(),
                    null
            );
        }
    }

    /** Master switch plus per-feature preferences. Email delivery is not configured in Phase 13. */
    @Transactional(readOnly = true)
    public boolean isTypeEnabled(UUID userId, NotificationType type) {
        UserSettings settings = settingsRepository.findById(userId).orElse(null);
        if (settings != null && !settings.isNotificationsEnabled()) {
            return false;
        }
        return switch (type) {
            case HABIT_REMINDER, DAILY_SUMMARY, STREAK_WARNING ->
                    settings == null || settings.isDailyReminder();
            case WEEKLY_SUMMARY -> settings != null && settings.isWeeklySummary();
            case GOAL_DEADLINE, GOAL_COMPLETED, ACHIEVEMENT_UNLOCKED -> true;
        };
    }

    private Notification requireOwned(UUID userId, UUID notificationId) {
        return notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(NotificationNotFoundException::new);
    }
}
