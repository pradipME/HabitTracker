package com.habitflow.habitflow.service;

import com.habitflow.habitflow.config.NotificationProperties;
import com.habitflow.habitflow.dto.HabitStreakResponse;
import com.habitflow.habitflow.entity.Goal;
import com.habitflow.habitflow.entity.GoalStatus;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.HabitReminder;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.entity.NotificationType;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.repository.GoalRepository;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitReminderRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.service.SchedulerLockService.Lease;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Server-side delivery engine. Every scan takes a database-backed lease so multiple application
 * instances cannot duplicate work, and every notification uses a unique dedupe key.
 */
@Service
public class NotificationSchedulingService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationSchedulingService.class);
    private static final int MISSED_CANDIDATE_DAYS = 8;
    private static final int RENEW_EVERY_ITEMS = 20;

    private final HabitReminderRepository reminderRepository;
    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final GoalRepository goalRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final StreakService streakService;
    private final SchedulerLockService lockService;
    private final NotificationProperties properties;
    private final Clock clock;

    public NotificationSchedulingService(
            HabitReminderRepository reminderRepository,
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            GoalRepository goalRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            StreakService streakService,
            SchedulerLockService lockService,
            NotificationProperties properties,
            Clock clock
    ) {
        this.reminderRepository = reminderRepository;
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.streakService = streakService;
        this.lockService = lockService;
        this.properties = properties;
        this.clock = clock;
    }

    /** Delivers due habit reminders; late occurrences are handled inside a bounded catch-up window. */
    public void processDueReminders() {
        Lease lease = acquire("habit-reminders");
        if (lease == null) {
            return;
        }
        try {
            int processed = 0;
            for (HabitReminder reminder : reminderRepository.findAllByEnabledTrue()) {
                try {
                    deliverReminder(reminder);
                } catch (RuntimeException exception) {
                    LOG.warn("Failed habit reminder scan for reminder {}", reminder.getId(), exception);
                }
                maybeRenew(lease, ++processed);
            }
        } finally {
            releaseQuietly(lease);
        }
    }

    /** Warns for goals whose deadline falls on a configured upcoming-day offset. */
    public void processGoalDeadlines() {
        Lease lease = acquire("goal-deadlines");
        if (lease == null) {
            return;
        }
        try {
            Set<Integer> offsets = new HashSet<>(Arrays.stream(properties.getGoalDeadlineDays()).boxed().toList());
            int processed = 0;
            for (Goal goal : goalRepository.findAllWithOwnerByStatusAndDeadlineNotNull(GoalStatus.ACTIVE)) {
                User user = goal.getUser();
                ZoneId zone = zoneFor(user, null);
                LocalDate today = LocalDate.now(clock.withZone(zone));
                long days = ChronoUnit.DAYS.between(today, goal.getDeadline());
                if (days < 0 || !offsets.contains((int) days)) {
                    maybeRenew(lease, ++processed);
                    continue;
                }
                String when = days == 0 ? "today" : "in " + days + " day" + (days == 1 ? "" : "s");
                notificationService.create(
                        user.getId(),
                        NotificationType.GOAL_DEADLINE,
                        "Goal deadline approaching",
                        "Goal \"" + goal.getTitle() + "\" is due " + when + ".",
                        "GOAL_DEADLINE:" + goal.getId() + ":" + goal.getDeadline() + ":" + days,
                        goal.getId().toString(),
                        goal.getDeadline().atStartOfDay()
                );
                maybeRenew(lease, ++processed);
            }
        } finally {
            releaseQuietly(lease);
        }
    }

    /**
     * Warns only when a scheduled active habit has a live streak at risk and no completion today.
     * A completion for some other habit does not rescue the streak mentioned by the message.
     */
    public void processStreakWarnings() {
        Lease lease = acquire("streak-warnings");
        if (lease == null) {
            return;
        }
        try {
            int processed = 0;
            for (User user : userRepository.findAll()) {
                maybeRenew(lease, ++processed);
                if (!notificationService.isTypeEnabled(user.getId(), NotificationType.STREAK_WARNING)) {
                    continue;
                }
                ZoneId zone = zoneFor(user, null);
                LocalDate today = LocalDate.now(clock.withZone(zone));
                List<Habit> scheduledToday = habitRepository.findAllByUserIdAndStatus(user.getId(), HabitStatus.ACTIVE)
                        .stream()
                        .filter(habit -> isScheduled(habit, today))
                        .toList();
                if (scheduledToday.isEmpty()) {
                    continue;
                }
                Map<UUID, HabitStreakResponse> streaks = streakService.getAllStreaks(user.getId()).stream()
                        .collect(Collectors.toMap(HabitStreakResponse::habitId, Function.identity(), (a, b) -> a));
                boolean atRisk = scheduledToday.stream().anyMatch(habit -> {
                    if (habitLogRepository.existsByHabitIdAndUserIdAndCompletionDate(
                            habit.getId(), user.getId(), today)) {
                        return false;
                    }
                    HabitStreakResponse streak = streaks.get(habit.getId());
                    return streak != null && streak.currentStreak() > 0;
                });
                if (!atRisk) {
                    continue;
                }
                notificationService.create(
                        user.getId(),
                        NotificationType.STREAK_WARNING,
                        "Keep your streak alive",
                        "You have not finished today's scheduled habits yet.",
                        "STREAK_WARNING:" + user.getId() + ":" + today,
                        null,
                        today.atStartOfDay()
                );
            }
        } finally {
            releaseQuietly(lease);
        }
    }

    /** Creates one local-evening summary per user after the configured hour. */
    public void processDailySummaries() {
        Lease lease = acquire("daily-summaries");
        if (lease == null) {
            return;
        }
        try {
            int processed = 0;
            for (User user : userRepository.findAll()) {
                maybeRenew(lease, ++processed);
                if (!notificationService.isTypeEnabled(user.getId(), NotificationType.DAILY_SUMMARY)) {
                    continue;
                }
                ZoneId zone = zoneFor(user, null);
                ZonedDateTime now = ZonedDateTime.now(clock.withZone(zone));
                if (now.getHour() < properties.getDailySummaryHour()) {
                    continue;
                }
                LocalDate today = now.toLocalDate();
                List<Habit> scheduled = habitRepository.findAllByUserIdAndStatus(user.getId(), HabitStatus.ACTIVE)
                        .stream()
                        .filter(habit -> isScheduled(habit, today))
                        .toList();
                Set<UUID> scheduledIds = scheduled.stream().map(Habit::getId).collect(Collectors.toSet());
                long completed = habitLogRepository
                        .findAllByUserIdAndCompletionDateOrderByCompletedAtDesc(user.getId(), today)
                        .stream()
                        .map(log -> log.getHabit().getId())
                        .filter(scheduledIds::contains)
                        .distinct()
                        .count();
                notificationService.create(
                        user.getId(),
                        NotificationType.DAILY_SUMMARY,
                        "Today's summary",
                        "You completed " + completed + " of " + scheduled.size()
                                + " scheduled habits today.",
                        "DAILY_SUMMARY:" + user.getId() + ":" + today,
                        null,
                        today.atStartOfDay()
                );
            }
        } finally {
            releaseQuietly(lease);
        }
    }

    /** Creates one configured weekly summary in each user's local timezone. */
    public void processWeeklySummaries() {
        Lease lease = acquire("weekly-summaries");
        if (lease == null) {
            return;
        }
        try {
            int processed = 0;
            for (User user : userRepository.findAll()) {
                maybeRenew(lease, ++processed);
                if (!notificationService.isTypeEnabled(user.getId(), NotificationType.WEEKLY_SUMMARY)) {
                    continue;
                }
                ZoneId zone = zoneFor(user, null);
                ZonedDateTime now = ZonedDateTime.now(clock.withZone(zone));
                if (now.getDayOfWeek() != properties.getWeeklySummaryDay()
                        || now.getHour() < properties.getWeeklySummaryHour()) {
                    continue;
                }
                LocalDate today = now.toLocalDate();
                LocalDate weekStart = today.with(WeekFields.ISO.dayOfWeek(), 1);
                List<HabitLog> logs = habitLogRepository
                        .findAllByUserIdAndCompletionDateBetweenOrderByCompletionDateAscCompletedAtAsc(
                                user.getId(), weekStart, today
                        );
                notificationService.create(
                        user.getId(),
                        NotificationType.WEEKLY_SUMMARY,
                        "Weekly summary",
                        "You recorded " + logs.size() + " habit completions this week.",
                        "WEEKLY_SUMMARY:" + user.getId() + ":" + weekStart,
                        null,
                        weekStart.atStartOfDay()
                );
            }
        } finally {
            releaseQuietly(lease);
        }
    }

    private void deliverReminder(HabitReminder reminder) {
        User user = reminder.getUser();
        if (!notificationService.isTypeEnabled(user.getId(), NotificationType.HABIT_REMINDER)) {
            return;
        }
        ZoneId zone = zoneFor(user, reminder.getTimezone());
        ZonedDateTime now = ZonedDateTime.now(clock.withZone(zone));
        ZonedDateTime earliest = now.minusMinutes(properties.getMissedWindowMinutes());
        Habit habit = reminder.getHabit();
        if (habit == null || habit.getStatus() != HabitStatus.ACTIVE) {
            return;
        }

        for (int offset = 0; offset <= MISSED_CANDIDATE_DAYS; offset++) {
            LocalDate date = now.toLocalDate().minusDays(offset);
            Set<DayOfWeek> weekdays = reminder.getWeekdays();
            if (weekdays != null && !weekdays.isEmpty() && !weekdays.contains(date.getDayOfWeek())) {
                continue;
            }
            LocalDateTime scheduled = LocalDateTime.of(date, reminder.getReminderTime());
            ZonedDateTime scheduledAt = scheduled.atZone(zone);
            if (scheduledAt.isAfter(now) || scheduledAt.isBefore(earliest)) {
                continue;
            }
            if (!isScheduled(habit, date)) {
                continue;
            }
            if (habitLogRepository.existsByHabitIdAndUserIdAndCompletionDate(
                    habit.getId(), user.getId(), date)) {
                continue;
            }
            notificationService.create(
                    user.getId(),
                    NotificationType.HABIT_REMINDER,
                    "Habit reminder",
                    "It is time for " + habit.getName() + ".",
                    "REMINDER:" + reminder.getId() + ":" + scheduled,
                    habit.getId().toString(),
                    scheduled
            );
            return;
        }
    }

    private boolean isScheduled(Habit habit, LocalDate date) {
        if (habit.getStatus() != HabitStatus.ACTIVE
                || date.isBefore(habit.getStartDate())
                || (habit.getEndDate() != null && date.isAfter(habit.getEndDate()))) {
            return false;
        }
        if (habit.getFrequency() == HabitFrequency.DAILY) {
            return true;
        }
        Set<DayOfWeek> weekdays = habit.getWeekdays();
        return weekdays != null && weekdays.contains(date.getDayOfWeek());
    }

    private ZoneId zoneFor(User user, String preferred) {
        try {
            String value = preferred == null || preferred.isBlank() ? user.getTimezone() : preferred;
            return ZoneId.of(TimezoneValidator.validate(value));
        } catch (RuntimeException exception) {
            LOG.warn("Invalid timezone for user {}; falling back to UTC", user.getId());
            return ZoneOffset.UTC;
        }
    }

    private Lease acquire(String lockName) {
        return lockService.acquire(lockName, Duration.ofSeconds(properties.getLockLeaseSeconds()));
    }

    /** A failing release must not mask the job's own outcome; the lease expires on its own anyway. */
    private void releaseQuietly(Lease lease) {
        try {
            lockService.release(lease);
        } catch (RuntimeException exception) {
            LOG.warn("Failed to release scheduler lease {}", lease.lockName(), exception);
        }
    }

    /** Periodically extends the lease inside long scans; ownership is verified by the lock service. */
    private void maybeRenew(Lease lease, int processed) {
        if (processed % RENEW_EVERY_ITEMS == 0) {
            lockService.renew(lease, Duration.ofSeconds(properties.getLockLeaseSeconds()));
        }
    }
}
