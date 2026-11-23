package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.CategoryResponse;
import com.habitflow.habitflow.dto.HabitStreakResponse;
import com.habitflow.habitflow.dto.StreakSummaryResponse;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.HabitNotFoundException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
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

/**
 * Calculates streaks from real HabitLog records. All reads are scoped to the JWT user.
 * Computation is batch-oriented: habits and logs are loaded once per request.
 */
@Service
@Transactional(readOnly = true)
public class StreakService {

    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final Clock clock;

    public StreakService(
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            UserRepository userRepository,
            CategoryService categoryService,
            Clock clock
    ) {
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
        this.clock = clock;
    }

    public HabitStreakResponse getHabitStreak(UUID userId, UUID habitId) {
        User user = requireUser(userId);
        Habit habit = habitRepository.findByIdAndUserId(habitId, userId)
                .orElseThrow(HabitNotFoundException::new);
        LocalDate today = LocalDate.now(clock.withZone(userZone(user)));
        List<LocalDate> completionDates = habitLogRepository
                .findAllByHabitIdAndUserIdOrderByCompletionDateDesc(habitId, userId)
                .stream()
                .map(HabitLog::getCompletionDate)
                .toList();
        CategoryResponse category = categoryService.resolve(userId, habit.getCategory());
        return calculate(habit, completionDates, today, category);
    }

    public List<HabitStreakResponse> getAllStreaks(UUID userId) {
        return calculateAll(userId).habits();
    }

    public StreakSummaryResponse getSummary(UUID userId) {
        return calculateAll(userId);
    }

    /** Largest number of scheduled habits completed on a single calendar day. */
    public int getMaxCompletionsInOneDay(UUID userId) {
        Activity activity = loadActivity(userId);
        Map<LocalDate, Integer> perDay = new HashMap<>();
        for (Habit habit : activity.habits()) {
            Set<LocalDate> completed = normalizeCompletions(
                    habit,
                    activity.completionsByHabit().getOrDefault(habit.getId(), List.of()),
                    effectiveEnd(habit, activity.today())
            );
            for (LocalDate date : completed) {
                perDay.merge(date, 1, Integer::sum);
            }
        }
        return perDay.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /** Completion rate across all scheduled habit days in a rolling window ending today. */
    public double getRollingConsistencyPercentage(UUID userId, int days) {
        if (days <= 0) {
            return 0.0;
        }
        Activity activity = loadActivity(userId);
        LocalDate from = activity.today().minusDays(days - 1L);
        int scheduled = 0;
        int completed = 0;
        for (Habit habit : activity.habits()) {
            LocalDate end = effectiveEnd(habit, activity.today());
            if (end.isBefore(from)) {
                continue;
            }
            Set<LocalDate> completionSet = normalizeCompletions(
                    habit,
                    activity.completionsByHabit().getOrDefault(habit.getId(), List.of()),
                    end
            );
            for (LocalDate day = from; !day.isAfter(end); day = day.plusDays(1)) {
                if (!isScheduled(habit, day)) {
                    continue;
                }
                scheduled++;
                if (completionSet.contains(day)) {
                    completed++;
                }
            }
        }
        return scheduled == 0 ? 0.0 : (completed * 100.0) / scheduled;
    }

    private Activity loadActivity(UUID userId) {
        User user = requireUser(userId);
        LocalDate today = LocalDate.now(clock.withZone(userZone(user)));
        List<Habit> habits = habitRepository.findAllByUserId(userId);
        Map<UUID, List<LocalDate>> completionsByHabit = habitLogRepository
                .findAllByUserIdOrderByCompletionDateAsc(userId)
                .stream()
                .collect(Collectors.groupingBy(
                        log -> log.getHabit().getId(),
                        Collectors.mapping(HabitLog::getCompletionDate, Collectors.toList())
                ));
        return new Activity(today, habits, completionsByHabit);
    }

    private StreakSummaryResponse calculateAll(UUID userId) {
        Activity activity = loadActivity(userId);
        List<Habit> habits = activity.habits();
        if (habits.isEmpty()) {
            return new StreakSummaryResponse(0, 0, 0, 0, 0, 0.0, List.of());
        }

        Map<String, CategoryResponse> categoryCache = new HashMap<>();
        Function<String, CategoryResponse> resolveCategory = value ->
                categoryCache.computeIfAbsent(value, key -> categoryService.resolve(userId, key));

        List<HabitStreakResponse> responses = habits.stream()
                .sorted(Comparator.comparing(Habit::getName, String.CASE_INSENSITIVE_ORDER))
                .map(habit -> calculate(
                        habit,
                        activity.completionsByHabit().getOrDefault(habit.getId(), List.of()),
                        activity.today(),
                        resolveCategory.apply(habit.getCategory())
                ))
                .toList();

        int habitsWithActiveStreak = 0;
        int totalCurrentStreakDays = 0;
        int longestStreak = 0;
        int totalCompletions = 0;
        double consistencySum = 0.0;
        for (HabitStreakResponse response : responses) {
            if (response.currentStreak() > 0) {
                habitsWithActiveStreak++;
            }
            totalCurrentStreakDays += response.currentStreak();
            longestStreak = Math.max(longestStreak, response.longestStreak());
            totalCompletions += response.totalCompletions();
            consistencySum += response.consistencyPercentage();
        }
        double averageConsistency = responses.isEmpty() ? 0.0 : consistencySum / responses.size();

        return new StreakSummaryResponse(
                responses.size(),
                habitsWithActiveStreak,
                totalCurrentStreakDays,
                longestStreak,
                totalCompletions,
                averageConsistency,
                responses
        );
    }

    private HabitStreakResponse calculate(
            Habit habit,
            List<LocalDate> rawCompletionDates,
            LocalDate today,
            CategoryResponse category
    ) {
        LocalDate effectiveEnd = effectiveEnd(habit, today);
        Set<LocalDate> completionSet = normalizeCompletions(habit, rawCompletionDates, effectiveEnd);

        List<LocalDate> scheduledDates = scheduledDates(habit, effectiveEnd);
        int totalScheduled = scheduledDates.size();
        int totalCompletions = countCompletionsOnSchedule(scheduledDates, completionSet);
        double consistency = totalScheduled == 0 ? 0.0 : (totalCompletions * 100.0) / totalScheduled;
        LocalDate lastCompletion = lastCompletion(completionSet);

        StreakStats stats = computeStreakStats(habit, scheduledDates, completionSet, today);

        return new HabitStreakResponse(
                habit.getId(),
                habit.getName(),
                habit.getIcon(),
                habit.getColor(),
                category.name(),
                habit.getStatus().name(),
                stats.currentStreak,
                stats.longestStreak,
                totalCompletions,
                consistency,
                lastCompletion,
                stats.bestStart,
                stats.bestEnd
        );
    }

    private LocalDate effectiveEnd(Habit habit, LocalDate today) {
        LocalDate end = today;
        if (habit.getEndDate() != null && habit.getEndDate().isBefore(end)) {
            end = habit.getEndDate();
        }
        return end;
    }

    private Set<LocalDate> normalizeCompletions(Habit habit, List<LocalDate> rawDates, LocalDate effectiveEnd) {
        Set<LocalDate> set = new HashSet<>();
        if (rawDates == null) {
            return set;
        }
        for (LocalDate date : rawDates) {
            if (date == null) {
                continue;
            }
            // Future dates are never counted. Dates outside schedule/range are ignored defensively.
            if (date.isAfter(effectiveEnd)) {
                continue;
            }
            if (date.isBefore(habit.getStartDate())) {
                continue;
            }
            if (isScheduled(habit, date)) {
                set.add(date);
            }
        }
        return set;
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

    private List<LocalDate> scheduledDates(Habit habit, LocalDate effectiveEnd) {
        if (effectiveEnd.isBefore(habit.getStartDate())) {
            return List.of();
        }
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate day = habit.getStartDate(); !day.isAfter(effectiveEnd); day = day.plusDays(1)) {
            if (isScheduled(habit, day)) {
                dates.add(day);
            }
        }
        return dates;
    }

    private int countCompletionsOnSchedule(List<LocalDate> scheduledDates, Set<LocalDate> completionSet) {
        int count = 0;
        for (LocalDate date : scheduledDates) {
            if (completionSet.contains(date)) {
                count++;
            }
        }
        return count;
    }

    private LocalDate lastCompletion(Set<LocalDate> completionSet) {
        return completionSet.stream().max(Comparator.naturalOrder()).orElse(null);
    }

    private StreakStats computeStreakStats(
            Habit habit,
            List<LocalDate> scheduledDates,
            Set<LocalDate> completionSet,
            LocalDate today
    ) {
        if (scheduledDates.isEmpty()) {
            return StreakStats.empty();
        }

        int longest = 0;
        LocalDate longestStart = null;
        LocalDate longestEnd = null;
        int run = 0;
        LocalDate runStart = null;

        for (LocalDate date : scheduledDates) {
            if (completionSet.contains(date)) {
                if (run == 0) {
                    runStart = date;
                }
                run++;
                if (run > longest) {
                    longest = run;
                    longestStart = runStart;
                    longestEnd = date;
                }
            } else {
                run = 0;
                runStart = null;
            }
        }

        int current = computeCurrentStreak(habit, scheduledDates, completionSet, today);
        return new StreakStats(current, longest, longestStart, longestEnd);
    }

    private int computeCurrentStreak(
            Habit habit,
            List<LocalDate> scheduledDates,
            Set<LocalDate> completionSet,
            LocalDate today
    ) {
        if (scheduledDates.isEmpty()) {
            return 0;
        }

        int index = latestScheduledIndexOnOrBefore(scheduledDates, today);
        if (index < 0) {
            return 0;
        }

        LocalDate anchor = scheduledDates.get(index);
        // Do not reset prematurely before today's completion deadline: if today is scheduled
        // but not completed yet, count streak from the previous scheduled day.
        if (anchor.isEqual(today) && isScheduled(habit, today) && !completionSet.contains(today)) {
            index--;
        }

        int streak = 0;
        for (int i = index; i >= 0; i--) {
            LocalDate date = scheduledDates.get(i);
            if (completionSet.contains(date)) {
                streak++;
            } else {
                break;
            }
        }
        return streak;
    }

    private int latestScheduledIndexOnOrBefore(List<LocalDate> scheduledDates, LocalDate today) {
        for (int i = scheduledDates.size() - 1; i >= 0; i--) {
            if (!scheduledDates.get(i).isAfter(today)) {
                return i;
            }
        }
        return -1;
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }

    private ZoneId userZone(User user) {
        return ZoneId.of(TimezoneValidator.validate(user.getTimezone()));
    }

    private record StreakStats(int currentStreak, int longestStreak, LocalDate bestStart, LocalDate bestEnd) {
        private static StreakStats empty() {
            return new StreakStats(0, 0, null, null);
        }
    }

    private record Activity(
            LocalDate today,
            List<Habit> habits,
            Map<UUID, List<LocalDate>> completionsByHabit
    ) {
    }
}
