package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.GoalHabitResponse;
import com.habitflow.habitflow.dto.GoalRequest;
import com.habitflow.habitflow.dto.GoalResponse;
import com.habitflow.habitflow.dto.GoalSummaryResponse;
import com.habitflow.habitflow.entity.Goal;
import com.habitflow.habitflow.entity.GoalHabit;
import com.habitflow.habitflow.entity.GoalStatus;
import com.habitflow.habitflow.entity.GoalType;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.GoalNotFoundException;
import com.habitflow.habitflow.exception.HabitNotFoundException;
import com.habitflow.habitflow.exception.InvalidSettingException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.gamification.AchievementEngine;
import com.habitflow.habitflow.repository.GoalHabitRepository;
import com.habitflow.habitflow.repository.GoalRepository;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Goals are measured exclusively from real HabitLog records. The stored currentProgress is a
 * refreshed cache; clients can never submit it. Status is derived from that computed progress.
 */
@Service
@Transactional
public class GoalService {

    private static final int MAX_TARGET_VALUE = 1_000_000;

    private final GoalRepository goalRepository;
    private final GoalHabitRepository goalHabitRepository;
    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final AchievementEngine achievementEngine;
    private final NotificationService notificationService;
    private final Clock clock;

    public GoalService(
            GoalRepository goalRepository,
            GoalHabitRepository goalHabitRepository,
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            UserRepository userRepository,
            CategoryService categoryService,
            AchievementEngine achievementEngine,
            NotificationService notificationService,
            Clock clock
    ) {
        this.goalRepository = goalRepository;
        this.goalHabitRepository = goalHabitRepository;
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
        this.achievementEngine = achievementEngine;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    public GoalResponse create(UUID userId, GoalRequest request) {
        User user = requireUser(userId);
        validate(request);
        List<Habit> habits = resolveHabits(userId, request.habitIds());
        String title = request.title().trim();
        String description = clean(request.description());

        Goal goal = new Goal(
                user,
                title,
                description,
                request.goalType(),
                request.targetValue(),
                request.startDate(),
                request.deadline()
        );
        for (Habit habit : habits) {
            goal.addHabit(new GoalHabit(goal, habit));
        }
        goalRepository.saveAndFlush(goal);

        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        refreshGoals(userId, List.of(goal), zone, today, true);
        return toResponse(goal, zone, today, categoryResolver(userId));
    }

    public List<GoalResponse> list(UUID userId, GoalStatus status) {
        User user = requireUser(userId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        List<Goal> goals = goalRepository.findAllByUserId(userId);
        // Reads refresh the stored cache but must never emit goal/achievement side effects.
        refreshGoals(userId, goals, zone, today, false);

        Function<String, com.habitflow.habitflow.dto.CategoryResponse> categories = categoryResolver(userId);
        return goals.stream()
                .filter(goal -> status == null || goal.getStatus() == status)
                .map(goal -> toResponse(goal, zone, today, categories))
                .sorted(Comparator.comparing(GoalResponse::createdAt).reversed())
                .toList();
    }

    public GoalResponse get(UUID userId, UUID goalId) {
        User user = requireUser(userId);
        Goal goal = requireGoal(userId, goalId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        refreshGoals(userId, List.of(goal), zone, today, false);
        return toResponse(goal, zone, today, categoryResolver(userId));
    }

    public GoalResponse update(UUID userId, UUID goalId, GoalRequest request) {
        User user = requireUser(userId);
        Goal goal = requireGoal(userId, goalId);
        validate(request);
        List<Habit> habits = resolveHabits(userId, request.habitIds());

        goal.updateDetails(
                request.title().trim(),
                clean(request.description()),
                request.goalType(),
                request.targetValue(),
                request.startDate(),
                request.deadline()
        );
        // Reuse unchanged links so the unique (goal_id, habit_id) constraint is never hit
        // by deleting and re-inserting the same relationship in one flush.
        Map<UUID, GoalHabit> existingLinks = goal.getHabits().stream()
                .collect(Collectors.toMap(link -> link.getHabit().getId(), Function.identity()));
        Set<UUID> desiredIds = habits.stream().map(Habit::getId).collect(Collectors.toSet());
        List<GoalHabit> obsolete = existingLinks.entrySet().stream()
                .filter(entry -> !desiredIds.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
        goal.getHabits().removeAll(obsolete);
        for (Habit habit : habits) {
            if (!existingLinks.containsKey(habit.getId())) {
                goal.addHabit(new GoalHabit(goal, habit));
            }
        }
        goalRepository.saveAndFlush(goal);

        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        refreshGoals(userId, List.of(goal), zone, today, true);
        return toResponse(goal, zone, today, categoryResolver(userId));
    }

    public void delete(UUID userId, UUID goalId) {
        Goal goal = requireGoal(userId, goalId);
        goalRepository.delete(goal);
        goalRepository.flush();
    }

    public GoalResponse cancel(UUID userId, UUID goalId) {
        User user = requireUser(userId);
        Goal goal = requireGoal(userId, goalId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        refreshGoals(userId, List.of(goal), zone, today, true);
        if (goal.getStatus() != GoalStatus.ACTIVE) {
            throw new InvalidSettingException("Only active goals can be cancelled.");
        }
        goal.setStatus(GoalStatus.CANCELLED);
        goalRepository.saveAndFlush(goal);
        return toResponse(goal, zone, today, categoryResolver(userId));
    }

    public GoalSummaryResponse summary(UUID userId) {
        User user = requireUser(userId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        List<Goal> goals = goalRepository.findAllByUserId(userId);
        refreshGoals(userId, goals, zone, today, false);

        Function<String, com.habitflow.habitflow.dto.CategoryResponse> categories = categoryResolver(userId);
        List<GoalResponse> responses = goals.stream()
                .map(goal -> toResponse(goal, zone, today, categories))
                .toList();

        long active = responses.stream().filter(g -> g.status() == GoalStatus.ACTIVE).count();
        long completed = responses.stream().filter(g -> g.status() == GoalStatus.COMPLETED).count();
        long failed = responses.stream().filter(g -> g.status() == GoalStatus.FAILED).count();
        long cancelled = responses.stream().filter(g -> g.status() == GoalStatus.CANCELLED).count();
        double overall = responses.stream()
                .filter(g -> g.status() != GoalStatus.CANCELLED)
                .mapToDouble(GoalResponse::progressPercentage)
                .average()
                .orElse(0.0);

        Comparator<GoalResponse> byDeadline = Comparator.comparing(
                GoalResponse::deadline,
                Comparator.nullsLast(Comparator.naturalOrder())
        );
        List<GoalResponse> activePreview = responses.stream()
                .filter(g -> g.status() == GoalStatus.ACTIVE)
                .sorted(byDeadline)
                .limit(5)
                .toList();
        List<GoalResponse> upcoming = responses.stream()
                .filter(g -> g.status() == GoalStatus.ACTIVE
                        && g.deadline() != null
                        && !g.deadline().isBefore(today))
                .sorted(Comparator.comparing(GoalResponse::deadline))
                .limit(5)
                .toList();
        List<GoalResponse> recent = responses.stream()
                .filter(g -> g.status() == GoalStatus.COMPLETED)
                .sorted(Comparator.comparing(GoalResponse::updatedAt).reversed())
                .limit(5)
                .toList();

        return new GoalSummaryResponse(
                zone.getId(),
                responses.size(),
                (int) active,
                (int) completed,
                (int) failed,
                (int) cancelled,
                overall,
                activePreview,
                upcoming,
                recent
        );
    }

    /** Called from tracking after a completion is saved or removed so goal status stays in sync. */
    public void refreshForHabitCompletion(UUID userId, UUID habitId) {
        User user = requireUser(userId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        List<Goal> affected = goalRepository.findAllByUserIdAndHabitId(userId, habitId);
        refreshGoals(userId, affected, zone, today, true);
    }

    private void validate(GoalRequest request) {
        if (request.goalType() == null) {
            throw new InvalidSettingException("Choose a goal type.");
        }
        if (request.targetValue() == null || request.targetValue() < 1
                || request.targetValue() > MAX_TARGET_VALUE) {
            throw new InvalidSettingException("Target value must be between 1 and " + MAX_TARGET_VALUE + ".");
        }
        if (request.startDate() == null) {
            throw new InvalidSettingException("Start date is required.");
        }
        if (request.deadline() != null && request.deadline().isBefore(request.startDate())) {
            throw new InvalidSettingException("Deadline must be on or after the start date.");
        }
        if (request.goalType() == GoalType.CUSTOM && request.deadline() == null) {
            throw new InvalidSettingException("Custom goals require a deadline.");
        }
        if (request.habitIds() == null || request.habitIds().isEmpty()) {
            throw new InvalidSettingException("Link at least one habit to a goal.");
        }
    }

    private List<Habit> resolveHabits(UUID userId, Collection<UUID> habitIds) {
        Map<UUID, Habit> resolved = new LinkedHashMap<>();
        for (UUID habitId : habitIds) {
            if (habitId == null) {
                throw new InvalidSettingException("Invalid habit identifier.");
            }
            if (resolved.containsKey(habitId)) {
                throw new InvalidSettingException("Link each habit to a goal only once.");
            }
            Habit habit = habitRepository.findByIdAndUserId(habitId, userId)
                    .orElseThrow(HabitNotFoundException::new);
            resolved.put(habitId, habit);
        }
        return new ArrayList<>(resolved.values());
    }

    /**
     * Refreshes stored progress/status for the supplied goals. When {@code emitEvents} is false
     * (read endpoints) the refresh is still persisted, but no achievement evaluation and no
     * goal-completed notifications are triggered.
     */
    private void refreshGoals(
            UUID userId,
            List<Goal> goals,
            ZoneId zone,
            LocalDate today,
            boolean emitEvents
    ) {
        if (goals.isEmpty()) {
            return;
        }
        Set<UUID> habitIds = goals.stream()
                .flatMap(goal -> goal.getHabits().stream())
                .map(link -> link.getHabit().getId())
                .collect(Collectors.toSet());
        LocalDate from = goals.stream()
                .map(Goal::getStartDate)
                .min(Comparator.naturalOrder())
                .orElse(today);
        if (from.isAfter(today)) {
            from = today;
        }

        // Goals with no linked habits are still refreshed: their progress is zero and their
        // status is derived from the deadline. Skipping them left stale progress/status behind
        // after a link was removed.
        Map<UUID, List<HabitLog>> logsByHabit = habitIds.isEmpty()
                ? Map.of()
                : habitLogRepository
                        .findAllByUserIdAndHabitIdInAndCompletionDateBetween(userId, habitIds, from, today)
                        .stream()
                        .collect(Collectors.groupingBy(log -> log.getHabit().getId()));

        List<Goal> newlyCompleted = new ArrayList<>();
        for (Goal goal : goals) {
            DateRange window = windowFor(goal, today);
            int progress = countProgress(goal, window, today, logsByHabit);
            GoalStatus previousStatus = goal.getStatus();
            GoalStatus derivedStatus = deriveStatus(goal, progress, today);
            goal.setCurrentProgress(progress);
            goal.setStatus(derivedStatus);
            if (previousStatus != GoalStatus.COMPLETED && derivedStatus == GoalStatus.COMPLETED) {
                newlyCompleted.add(goal);
            }
        }
        goalRepository.saveAllAndFlush(goals);
        if (emitEvents && !newlyCompleted.isEmpty()) {
            achievementEngine.evaluateAfterGoalCompletion(userId);
            notificationService.createGoalCompletedNotifications(userId, newlyCompleted);
        }
    }

    private int countProgress(
            Goal goal,
            DateRange window,
            LocalDate today,
            Map<UUID, List<HabitLog>> logsByHabit
    ) {
        if (window.from().isAfter(window.to())) {
            return 0;
        }
        Set<UUID> linkedIds = goal.getHabits().stream()
                .map(link -> link.getHabit().getId())
                .collect(Collectors.toSet());
        Set<String> counted = new HashSet<>();
        int progress = 0;
        for (Map.Entry<UUID, List<HabitLog>> entry : logsByHabit.entrySet()) {
            if (!linkedIds.contains(entry.getKey())) {
                continue;
            }
            for (HabitLog log : entry.getValue()) {
                LocalDate date = log.getCompletionDate();
                if (date == null || date.isBefore(window.from()) || date.isAfter(window.to())
                        || date.isAfter(today)) {
                    continue;
                }
                Habit habit = log.getHabit();
                if (habit == null || !isScheduled(habit, date)) {
                    continue;
                }
                // HabitLog is unique per habit/day; the key guards against any duplicate counting.
                if (counted.add(habit.getId() + "|" + date)) {
                    progress++;
                }
            }
        }
        return progress;
    }

    private DateRange windowFor(Goal goal, LocalDate today) {
        LocalDate anchor = goal.getDeadline() != null && goal.getDeadline().isBefore(today)
                ? goal.getDeadline()
                : today;
        LocalDate start = switch (goal.getGoalType()) {
            case DAILY -> anchor;
            case WEEKLY -> anchor.with(WeekFields.ISO.dayOfWeek(), 1);
            case MONTHLY -> YearMonth.from(anchor).atDay(1);
            case CUSTOM -> goal.getStartDate();
        };
        if (start.isBefore(goal.getStartDate())) {
            start = goal.getStartDate();
        }
        return new DateRange(start, anchor);
    }

    private GoalStatus deriveStatus(Goal goal, int progress, LocalDate today) {
        if (goal.getStatus() == GoalStatus.CANCELLED) {
            return GoalStatus.CANCELLED;
        }
        if (progress >= goal.getTargetValue()) {
            return GoalStatus.COMPLETED;
        }
        if (goal.getDeadline() != null && goal.getDeadline().isBefore(today)) {
            return GoalStatus.FAILED;
        }
        return GoalStatus.ACTIVE;
    }

    private boolean isScheduled(Habit habit, LocalDate date) {
        if (date.isBefore(habit.getStartDate())) {
            return false;
        }
        if (habit.getEndDate() != null && date.isAfter(habit.getEndDate())) {
            return false;
        }
        if (habit.getFrequency() == HabitFrequency.DAILY) {
            return true;
        }
        Set<DayOfWeek> weekdays = habit.getWeekdays();
        return weekdays != null && weekdays.contains(date.getDayOfWeek());
    }

    private GoalResponse toResponse(
            Goal goal,
            ZoneId zone,
            LocalDate today,
            Function<String, com.habitflow.habitflow.dto.CategoryResponse> categories
    ) {
        int target = goal.getTargetValue();
        int progress = goal.getCurrentProgress();
        double percentage = target == 0 ? 0.0 : Math.min(100.0, (progress * 100.0) / target);
        boolean overdue = goal.getDeadline() != null
                && goal.getDeadline().isBefore(today)
                && goal.getStatus() == GoalStatus.FAILED;
        Long daysRemaining = goal.getDeadline() == null
                ? null
                : ChronoUnit.DAYS.between(today, goal.getDeadline());

        Map<String, com.habitflow.habitflow.dto.CategoryResponse> categoryCache = new HashMap<>();
        List<GoalHabitResponse> habits = goal.getHabits().stream()
                .map(GoalHabit::getHabit)
                .sorted(Comparator.comparing(Habit::getName, String.CASE_INSENSITIVE_ORDER))
                .map(habit -> {
                    com.habitflow.habitflow.dto.CategoryResponse category = categoryCache.computeIfAbsent(
                            habit.getCategory(), categories
                    );
                    return new GoalHabitResponse(
                            habit.getId(),
                            habit.getName(),
                            habit.getIcon(),
                            habit.getColor(),
                            category == null ? "" : category.name(),
                            habit.getStatus().name()
                    );
                })
                .toList();

        return new GoalResponse(
                goal.getId(),
                goal.getTitle(),
                goal.getDescription(),
                goal.getGoalType(),
                target,
                progress,
                percentage,
                goal.getStartDate(),
                goal.getDeadline(),
                goal.getStatus(),
                overdue,
                daysRemaining,
                zone.getId(),
                habits,
                goal.getCreatedAt(),
                goal.getUpdatedAt()
        );
    }

    private Function<String, com.habitflow.habitflow.dto.CategoryResponse> categoryResolver(UUID userId) {
        Map<String, com.habitflow.habitflow.dto.CategoryResponse> cache = new HashMap<>();
        return value -> cache.computeIfAbsent(value, key -> categoryService.resolve(userId, key));
    }

    private Goal requireGoal(UUID userId, UUID goalId) {
        return goalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(GoalNotFoundException::new);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }

    private ZoneId userZone(User user) {
        return ZoneId.of(TimezoneValidator.validate(user.getTimezone()));
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record DateRange(LocalDate from, LocalDate to) {
    }
}
