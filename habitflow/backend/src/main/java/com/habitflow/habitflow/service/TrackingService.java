package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.CategoryResponse;
import com.habitflow.habitflow.dto.DailyHistoryEntry;
import com.habitflow.habitflow.dto.DailyProgressResponse;
import com.habitflow.habitflow.dto.HabitLogResponse;
import com.habitflow.habitflow.dto.HabitResponse;
import com.habitflow.habitflow.dto.TrackedHabitResponse;
import com.habitflow.habitflow.dto.TrackingHistoryResponse;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.CompletionNotFoundException;
import com.habitflow.habitflow.exception.DuplicateCompletionException;
import com.habitflow.habitflow.exception.FutureDateException;
import com.habitflow.habitflow.exception.HabitNotScheduledException;
import com.habitflow.habitflow.exception.HabitNotFoundException;
import com.habitflow.habitflow.exception.InvalidSettingException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.gamification.AchievementEngine;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Daily completion engine. Every query is scoped to the JWT user id. */
@Service
@Transactional
public class TrackingService {

    private static final int MAX_HISTORY_DAYS = 366;

    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final GoalService goalService;
    private final AchievementEngine achievementEngine;
    private final Clock clock;

    public TrackingService(
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            UserRepository userRepository,
            CategoryService categoryService,
            GoalService goalService,
            AchievementEngine achievementEngine,
            Clock clock
    ) {
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
        this.goalService = goalService;
        this.achievementEngine = achievementEngine;
        this.clock = clock;
    }

    /** Completes a scheduled habit. Null date means today in the user's timezone. */
    public HabitLogResponse completeHabit(UUID userId, UUID habitId, LocalDate requestedDate) {
        User user = requireUser(userId);
        Habit habit = requireOwnedHabit(userId, habitId);
        ZoneId zone = userZone(user);
        LocalDate completionDate = resolveDate(zone, requestedDate);
        requireScheduled(habit, completionDate);

        if (habitLogRepository.existsByHabitIdAndUserIdAndCompletionDate(habitId, userId, completionDate)) {
            throw new DuplicateCompletionException();
        }

        HabitLog log = new HabitLog(
                habit,
                user,
                completionDate,
                LocalDateTime.now(clock.withZone(zone)),
                LocalDateTime.now(clock)
        );
        try {
            habitLogRepository.saveAndFlush(log);
        } catch (DataIntegrityViolationException exception) {
            // The database constraint is the final guard against duplicate completions.
            throw new DuplicateCompletionException();
        }
        goalService.refreshForHabitCompletion(userId, habitId);
        achievementEngine.evaluateAfterHabitCompletion(userId);
        return HabitLogResponse.from(log, categoryService.resolve(userId, habit.getCategory()));
    }

    /** Removes a completion, allowing a habit to be undone on any tracked date. */
    public HabitLogResponse undoCompletion(UUID userId, UUID habitId, LocalDate requestedDate) {
        User user = requireUser(userId);
        Habit habit = requireOwnedHabit(userId, habitId);
        LocalDate completionDate = resolveDate(userZone(user), requestedDate);

        HabitLog log = habitLogRepository
                .findByHabitIdAndUserIdAndCompletionDate(habitId, userId, completionDate)
                .orElseThrow(CompletionNotFoundException::new);
        habitLogRepository.delete(log);
        habitLogRepository.flush();
        goalService.refreshForHabitCompletion(userId, habitId);
        achievementEngine.evaluateAfterHabitUndo(userId);
        return HabitLogResponse.from(log, categoryService.resolve(userId, habit.getCategory()));
    }

    @Transactional(readOnly = true)
    public List<HabitLogResponse> listLogs(UUID userId, UUID habitId) {
        Habit habit = requireOwnedHabit(userId, habitId);
        CategoryResponse category = categoryService.resolve(userId, habit.getCategory());
        return habitLogRepository.findAllByHabitIdAndUserIdOrderByCompletionDateDesc(habitId, userId)
                .stream()
                .map(log -> HabitLogResponse.from(log, category))
                .toList();
    }

    @Transactional(readOnly = true)
    public DailyProgressResponse today(UUID userId) {
        User user = requireUser(userId);
        return progressForDate(user, resolveDate(userZone(user), null));
    }

    @Transactional(readOnly = true)
    public DailyProgressResponse date(UUID userId, LocalDate requestedDate) {
        User user = requireUser(userId);
        return progressForDate(user, resolveDate(userZone(user), requestedDate));
    }

    @Transactional(readOnly = true)
    public TrackingHistoryResponse history(UUID userId, LocalDate from, LocalDate to) {
        User user = requireUser(userId);
        ZoneId zone = userZone(user);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate resolvedTo = to == null ? today : to;
        LocalDate resolvedFrom = from == null ? resolvedTo.minusDays(29) : from;

        if (resolvedTo.isAfter(today)) {
            throw new FutureDateException();
        }
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new InvalidSettingException("History start date must be on or before the end date.");
        }
        if (ChronoUnit.DAYS.between(resolvedFrom, resolvedTo) >= MAX_HISTORY_DAYS) {
            throw new InvalidSettingException("History range cannot exceed 366 days.");
        }

        // Batch-load the whole range once instead of running progressForDate() per day.
        List<Habit> activeHabits = habitRepository.findAllByUserIdAndStatus(userId, HabitStatus.ACTIVE);
        Map<LocalDate, List<HabitLog>> logsByDate = habitLogRepository
                .findAllByUserIdAndCompletionDateBetweenOrderByCompletionDateAscCompletedAtAsc(
                        userId, resolvedFrom, resolvedTo
                )
                .stream()
                .collect(Collectors.groupingBy(HabitLog::getCompletionDate));

        Map<String, CategoryResponse> categoryCache = new HashMap<>();
        Function<String, CategoryResponse> resolveCategory = value ->
                categoryCache.computeIfAbsent(value, key -> categoryService.resolve(userId, key));

        List<DailyHistoryEntry> days = new ArrayList<>();
        for (LocalDate day = resolvedFrom; !day.isAfter(resolvedTo); day = day.plusDays(1)) {
            DailyProgressResponse progress = buildProgress(
                    user, day, activeHabits, logsByDate.getOrDefault(day, List.of()), resolveCategory
            );
            days.add(new DailyHistoryEntry(
                    progress.date(),
                    progress.totalScheduled(),
                    progress.completed(),
                    progress.pending(),
                    progress.percentage(),
                    progress.completions()
            ));
        }
        return new TrackingHistoryResponse(resolvedFrom, resolvedTo, zone.getId(), days);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }

    private Habit requireOwnedHabit(UUID userId, UUID habitId) {
        return habitRepository.findByIdAndUserId(habitId, userId)
                .orElseThrow(HabitNotFoundException::new);
    }

    private ZoneId userZone(User user) {
        return ZoneId.of(TimezoneValidator.validate(user.getTimezone()));
    }

    private LocalDate resolveDate(ZoneId zone, LocalDate requestedDate) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        if (requestedDate == null) {
            return today;
        }
        if (requestedDate.isAfter(today)) {
            throw new FutureDateException();
        }
        return requestedDate;
    }

    private void requireScheduled(Habit habit, LocalDate date) {
        if (habit.getStatus() != HabitStatus.ACTIVE
                || date.isBefore(habit.getStartDate())
                || (habit.getEndDate() != null && date.isAfter(habit.getEndDate()))
                || !isScheduledWeekday(habit, date.getDayOfWeek())) {
            throw new HabitNotScheduledException();
        }
    }

    private boolean isScheduledWeekday(Habit habit, DayOfWeek day) {
        if (habit.getFrequency() == HabitFrequency.DAILY) {
            return true;
        }
        Set<DayOfWeek> weekdays = habit.getWeekdays();
        return weekdays != null && weekdays.contains(day);
    }

    private DailyProgressResponse progressForDate(User user, LocalDate date) {
        Map<String, CategoryResponse> categoryCache = new HashMap<>();
        Function<String, CategoryResponse> resolveCategory = value ->
                categoryCache.computeIfAbsent(value, key -> categoryService.resolve(user.getId(), key));
        return buildProgress(
                user,
                date,
                habitRepository.findAllByUserIdAndStatus(user.getId(), HabitStatus.ACTIVE),
                habitLogRepository.findAllByUserIdAndCompletionDateOrderByCompletedAtDesc(user.getId(), date),
                resolveCategory
        );
    }

    /** Builds one day's response from already-loaded habits/logs (shared across history days). */
    private DailyProgressResponse buildProgress(
            User user,
            LocalDate date,
            List<Habit> activeHabits,
            List<HabitLog> logsForDate,
            Function<String, CategoryResponse> resolveCategory
    ) {
        List<Habit> scheduled = activeHabits.stream()
                .filter(habit -> !date.isBefore(habit.getStartDate()))
                .filter(habit -> habit.getEndDate() == null || !date.isAfter(habit.getEndDate()))
                .filter(habit -> isScheduledWeekday(habit, date.getDayOfWeek()))
                .sorted(Comparator.comparing(Habit::getName))
                .toList();
        Set<UUID> scheduledIds = scheduled.stream()
                .map(Habit::getId)
                .collect(Collectors.toCollection(HashSet::new));

        Map<UUID, HabitLog> logByHabit = logsForDate.stream()
                .filter(log -> scheduledIds.contains(log.getHabit().getId()))
                .collect(Collectors.toMap(
                        log -> log.getHabit().getId(),
                        Function.identity(),
                        (first, ignored) -> first
                ));

        List<TrackedHabitResponse> tracked = new ArrayList<>();
        for (Habit habit : scheduled) {
            CategoryResponse category = resolveCategory.apply(habit.getCategory());
            HabitLog log = logByHabit.get(habit.getId());
            tracked.add(new TrackedHabitResponse(
                    HabitResponse.from(habit, category),
                    log != null,
                    log == null ? null : HabitLogResponse.from(log, category)
            ));
        }

        List<HabitLogResponse> completions = tracked.stream()
                .filter(TrackedHabitResponse::completed)
                .map(TrackedHabitResponse::log)
                .sorted(Comparator.comparing(HabitLogResponse::completedAt).reversed())
                .toList();
        int total = tracked.size();
        int completed = completions.size();
        int pending = total - completed;
        double percentage = total == 0 ? 0.0 : (completed * 100.0) / total;

        return new DailyProgressResponse(
                date,
                userZone(user).getId(),
                total,
                completed,
                pending,
                percentage,
                tracked,
                completions
        );
    }
}
