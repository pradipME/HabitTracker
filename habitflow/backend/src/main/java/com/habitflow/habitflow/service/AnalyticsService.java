package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.AnalyticsHabitsResponse;
import com.habitflow.habitflow.dto.AnalyticsOverviewResponse;
import com.habitflow.habitflow.dto.AnalyticsSummaryResponse;
import com.habitflow.habitflow.dto.AnalyticsTrendPoint;
import com.habitflow.habitflow.dto.AnalyticsTrendsResponse;
import com.habitflow.habitflow.dto.CategoryResponse;
import com.habitflow.habitflow.dto.HabitStreakResponse;
import com.habitflow.habitflow.dto.HabitPerformanceResponse;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.InvalidSettingException;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Analytics calculated from real Habit and HabitLog records.
 * Batch loads habits + user logs once per request to avoid N+1 queries.
 */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int MAX_RANGE_DAYS = 3660; // ~10 years, guards runaway requests

    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final StreakService streakService;
    private final Clock clock;

    public AnalyticsService(
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            UserRepository userRepository,
            CategoryService categoryService,
            StreakService streakService,
            Clock clock
    ) {
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
        this.streakService = streakService;
        this.clock = clock;
    }

    public AnalyticsOverviewResponse overview(UUID userId, LocalDate from, LocalDate to, String period) {
        // Overview/trend responses never expose streak fields; skip the streak engine entirely.
        AnalyticsContext ctx = buildContext(userId, from, to, period, false);
        return buildOverview(ctx);
    }

    public AnalyticsTrendsResponse trends(UUID userId, LocalDate from, LocalDate to, String period) {
        AnalyticsContext ctx = buildContext(userId, from, to, period, false);
        String normalizedPeriod = normalizePeriod(period);
        List<AnalyticsTrendPoint> points = buildTrend(ctx, normalizedPeriod);
        return new AnalyticsTrendsResponse(ctx.from, ctx.to, ctx.zone.getId(), normalizedPeriod, points);
    }

    public AnalyticsHabitsResponse habits(UUID userId, LocalDate from, LocalDate to, String period) {
        AnalyticsContext ctx = buildContext(userId, from, to, period, true);
        List<HabitPerformanceResponse> performances = buildHabitPerformances(ctx);
        return new AnalyticsHabitsResponse(
                ctx.from,
                ctx.to,
                ctx.zone.getId(),
                performances,
                bestPerforming(performances),
                leastConsistent(performances)
        );
    }

    public AnalyticsSummaryResponse summary(UUID userId, LocalDate from, LocalDate to, String period) {
        AnalyticsContext ctx = buildContext(userId, from, to, period, true);
        List<HabitPerformanceResponse> performances = buildHabitPerformances(ctx);
        return new AnalyticsSummaryResponse(
                ctx.from,
                ctx.to,
                ctx.zone.getId(),
                buildOverview(ctx),
                buildTrend(ctx, "DAY"),
                buildTrend(ctx, "WEEK"),
                buildTrend(ctx, "MONTH"),
                bestPerforming(performances),
                leastConsistent(performances)
        );
    }

    private AnalyticsContext buildContext(
            UUID userId, LocalDate from, LocalDate to, String period, boolean includeStreaks
    ) {
        User user = userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        ZoneId zone = ZoneId.of(TimezoneValidator.validate(user.getTimezone()));
        LocalDate today = LocalDate.now(clock.withZone(zone));
        DateRange range = resolveRange(from, to, period, today);

        List<Habit> habits = habitRepository.findAllByUserId(userId);
        Map<UUID, Set<LocalDate>> completionsByHabit = habitLogRepository
                .findAllByUserIdAndCompletionDateBetweenOrderByCompletionDateAscCompletedAtAsc(userId, range.from, range.to)
                .stream()
                .collect(Collectors.groupingBy(
                        log -> log.getHabit().getId(),
                        Collectors.mapping(HabitLog::getCompletionDate, Collectors.toCollection(HashSet::new))
                ));

        // Only the habits/summary responses expose streak fields. Reuse Phase 8 calculations so
        // those values match the streak endpoints, but never pay for them on overview/trends.
        Map<UUID, HabitStreakResponse> streaksByHabit = includeStreaks
                ? streakService.getAllStreaks(userId).stream()
                        .collect(Collectors.toMap(HabitStreakResponse::habitId, Function.identity(), (a, b) -> a))
                : Map.of();

        Map<String, CategoryResponse> categoryCache = new HashMap<>();
        Function<String, CategoryResponse> resolveCategory = value ->
                categoryCache.computeIfAbsent(value, key -> categoryService.resolve(userId, key));

        return new AnalyticsContext(
                userId, zone, range.from, range.to, habits, completionsByHabit, streaksByHabit, resolveCategory
        );
    }

    private DateRange resolveRange(LocalDate from, LocalDate to, String period, LocalDate today) {
        String normalizedPeriod = normalizePeriod(period);
        LocalDate resolvedTo = to != null ? to : today;
        if (resolvedTo.isAfter(today)) {
            throw new InvalidSettingException("Analytics end date cannot be in the future.");
        }

        LocalDate resolvedFrom;
        if (from != null) {
            resolvedFrom = from;
        } else {
            resolvedFrom = switch (normalizedPeriod) {
                case "DAY" -> resolvedTo.minusDays(29);
                case "WEEK" -> resolvedTo.minusWeeks(11).with(WeekFields.ISO.dayOfWeek(), 1);
                case "MONTH" -> YearMonth.from(resolvedTo.minusMonths(11)).atDay(1);
                case "YEAR" -> resolvedTo.minusYears(4).withDayOfYear(1);
                default -> resolvedTo.minusDays(29);
            };
        }

        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new InvalidSettingException("Analytics start date must be on or before the end date.");
        }
        if (ChronoUnit.DAYS.between(resolvedFrom, resolvedTo) > MAX_RANGE_DAYS) {
            throw new InvalidSettingException("Analytics date range is too large.");
        }
        return new DateRange(resolvedFrom, resolvedTo);
    }

    private String normalizePeriod(String period) {
        if (period == null || period.isBlank()) {
            return "DAY";
        }
        String normalized = period.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "DAY", "DAILY" -> "DAY";
            case "WEEK", "WEEKLY" -> "WEEK";
            case "MONTH", "MONTHLY" -> "MONTH";
            case "YEAR", "YEARLY" -> "YEAR";
            default -> throw new InvalidSettingException("Period must be DAY, WEEK, MONTH, or YEAR.");
        };
    }

    private AnalyticsOverviewResponse buildOverview(AnalyticsContext ctx) {
        int totalScheduled = 0;
        int totalCompleted = 0;
        int activeHabits = 0;
        int archivedHabits = 0;
        double consistencySum = 0.0;

        for (Habit habit : ctx.habits) {
            if (habit.getStatus() == HabitStatus.ACTIVE) activeHabits++;
            if (habit.getStatus() == HabitStatus.ARCHIVED) archivedHabits++;
            HabitMetrics metrics = metricsForHabit(habit, ctx.from, ctx.to, ctx.completionsByHabit);
            totalScheduled += metrics.scheduled;
            totalCompleted += metrics.completed;
            consistencySum += metrics.consistency;
        }

        int totalMissed = Math.max(0, totalScheduled - totalCompleted);
        double overallCompletion = totalScheduled == 0 ? 0.0 : (totalCompleted * 100.0) / totalScheduled;
        double avgConsistency = ctx.habits.isEmpty() ? 0.0 : consistencySum / ctx.habits.size();

        return new AnalyticsOverviewResponse(
                ctx.from,
                ctx.to,
                ctx.zone.getId(),
                totalScheduled,
                totalCompleted,
                totalMissed,
                overallCompletion,
                avgConsistency,
                totalCompleted,
                activeHabits,
                archivedHabits
        );
    }

    private List<AnalyticsTrendPoint> buildTrend(AnalyticsContext ctx, String period) {
        return switch (period) {
            case "DAY" -> buildDailyTrend(ctx);
            case "WEEK" -> buildWeeklyTrend(ctx);
            case "MONTH" -> buildMonthlyTrend(ctx);
            case "YEAR" -> buildYearlyTrend(ctx);
            default -> buildDailyTrend(ctx);
        };
    }

    private List<AnalyticsTrendPoint> buildDailyTrend(AnalyticsContext ctx) {
        List<AnalyticsTrendPoint> points = new ArrayList<>();
        for (LocalDate day = ctx.from; !day.isAfter(ctx.to); day = day.plusDays(1)) {
            DayTotals totals = totalsForDate(ctx, day);
            points.add(point(day.toString(), day, day, totals.scheduled, totals.completed));
        }
        return points;
    }

    private List<AnalyticsTrendPoint> buildWeeklyTrend(AnalyticsContext ctx) {
        List<AnalyticsTrendPoint> points = new ArrayList<>();
        WeekFields wf = WeekFields.ISO;
        LocalDate cursor = ctx.from.with(wf.dayOfWeek(), 1);
        while (!cursor.isAfter(ctx.to)) {
            LocalDate weekStart = cursor.isBefore(ctx.from) ? ctx.from : cursor;
            LocalDate weekEndNominal = cursor.plusDays(6);
            LocalDate weekEnd = weekEndNominal.isAfter(ctx.to) ? ctx.to : weekEndNominal;
            int scheduled = 0;
            int completed = 0;
            for (LocalDate day = weekStart; !day.isAfter(weekEnd); day = day.plusDays(1)) {
                DayTotals totals = totalsForDate(ctx, day);
                scheduled += totals.scheduled;
                completed += totals.completed;
            }
            String label = weekStart.getMonthValue() + "/" + weekStart.getDayOfMonth();
            points.add(point(label, weekStart, weekEnd, scheduled, completed));
            cursor = cursor.plusWeeks(1);
        }
        return points;
    }

    private List<AnalyticsTrendPoint> buildMonthlyTrend(AnalyticsContext ctx) {
        List<AnalyticsTrendPoint> points = new ArrayList<>();
        YearMonth cursor = YearMonth.from(ctx.from);
        YearMonth end = YearMonth.from(ctx.to);
        while (!cursor.isAfter(end)) {
            LocalDate monthStart = cursor.atDay(1).isBefore(ctx.from) ? ctx.from : cursor.atDay(1);
            LocalDate monthEndNominal = cursor.atEndOfMonth();
            LocalDate monthEnd = monthEndNominal.isAfter(ctx.to) ? ctx.to : monthEndNominal;
            int scheduled = 0;
            int completed = 0;
            for (LocalDate day = monthStart; !day.isAfter(monthEnd); day = day.plusDays(1)) {
                DayTotals totals = totalsForDate(ctx, day);
                scheduled += totals.scheduled;
                completed += totals.completed;
            }
            String label = cursor.getMonth().name().substring(0, 3) + " " + cursor.getYear();
            points.add(point(label, monthStart, monthEnd, scheduled, completed));
            cursor = cursor.plusMonths(1);
        }
        return points;
    }

    private List<AnalyticsTrendPoint> buildYearlyTrend(AnalyticsContext ctx) {
        List<AnalyticsTrendPoint> points = new ArrayList<>();
        int startYear = ctx.from.getYear();
        int endYear = ctx.to.getYear();
        for (int year = startYear; year <= endYear; year++) {
            LocalDate yearStart = LocalDate.of(year, 1, 1).isBefore(ctx.from) ? ctx.from : LocalDate.of(year, 1, 1);
            LocalDate yearEndNominal = LocalDate.of(year, 12, 31);
            LocalDate yearEnd = yearEndNominal.isAfter(ctx.to) ? ctx.to : yearEndNominal;
            int scheduled = 0;
            int completed = 0;
            for (LocalDate day = yearStart; !day.isAfter(yearEnd); day = day.plusDays(1)) {
                DayTotals totals = totalsForDate(ctx, day);
                scheduled += totals.scheduled;
                completed += totals.completed;
            }
            points.add(point(String.valueOf(year), yearStart, yearEnd, scheduled, completed));
        }
        return points;
    }

    private AnalyticsTrendPoint point(String label, LocalDate start, LocalDate end, int scheduled, int completed) {
        int missed = Math.max(0, scheduled - completed);
        double percentage = scheduled == 0 ? 0.0 : (completed * 100.0) / scheduled;
        return new AnalyticsTrendPoint(label, start, end, scheduled, completed, missed, percentage);
    }

    private DayTotals totalsForDate(AnalyticsContext ctx, LocalDate date) {
        int scheduled = 0;
        int completed = 0;
        for (Habit habit : ctx.habits) {
            if (!isScheduled(habit, date)) {
                continue;
            }
            scheduled++;
            Set<LocalDate> completions = ctx.completionsByHabit.get(habit.getId());
            if (completions != null && completions.contains(date)) {
                completed++;
            }
        }
        return new DayTotals(scheduled, completed);
    }

    private List<HabitPerformanceResponse> buildHabitPerformances(AnalyticsContext ctx) {
        return ctx.habits.stream()
                .map(habit -> performanceForHabit(habit, ctx))
                .sorted(Comparator.comparing(HabitPerformanceResponse::completionPercentage).reversed()
                        .thenComparing(HabitPerformanceResponse::completed).reversed()
                        .thenComparing(HabitPerformanceResponse::habitName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private HabitPerformanceResponse performanceForHabit(Habit habit, AnalyticsContext ctx) {
        HabitMetrics metrics = metricsForHabit(habit, ctx.from, ctx.to, ctx.completionsByHabit);
        HabitStreakResponse streak = ctx.streaksByHabit.get(habit.getId());
        CategoryResponse category = ctx.resolveCategory.apply(habit.getCategory());
        LocalDate lastCompletion = lastCompletionInRange(ctx.completionsByHabit.get(habit.getId()), ctx.from, ctx.to);
        int missed = Math.max(0, metrics.scheduled - metrics.completed);
        double completion = metrics.scheduled == 0 ? 0.0 : (metrics.completed * 100.0) / metrics.scheduled;
        return new HabitPerformanceResponse(
                habit.getId(),
                habit.getName(),
                habit.getIcon(),
                habit.getColor(),
                category.name(),
                habit.getStatus().name(),
                metrics.scheduled,
                metrics.completed,
                missed,
                completion,
                metrics.consistency,
                streak == null ? 0 : streak.currentStreak(),
                streak == null ? 0 : streak.longestStreak(),
                lastCompletion
        );
    }

    private HabitMetrics metricsForHabit(Habit habit, LocalDate from, LocalDate to, Map<UUID, Set<LocalDate>> completionsByHabit) {
        LocalDate start = from.isBefore(habit.getStartDate()) ? habit.getStartDate() : from;
        LocalDate habitEndLimit = habit.getEndDate() != null && habit.getEndDate().isBefore(to) ? habit.getEndDate() : to;
        if (habitEndLimit.isBefore(start)) {
            return new HabitMetrics(0, 0, 0.0);
        }
        Set<LocalDate> completions = completionsByHabit.getOrDefault(habit.getId(), Set.of());
        int scheduled = 0;
        int completed = 0;
        for (LocalDate day = start; !day.isAfter(habitEndLimit); day = day.plusDays(1)) {
            if (!isScheduled(habit, day)) continue;
            scheduled++;
            if (completions.contains(day)) completed++;
        }
        double consistency = scheduled == 0 ? 0.0 : (completed * 100.0) / scheduled;
        return new HabitMetrics(scheduled, completed, consistency);
    }

    private LocalDate lastCompletionInRange(Set<LocalDate> completions, LocalDate from, LocalDate to) {
        if (completions == null || completions.isEmpty()) return null;
        return completions.stream()
                .filter(d -> !d.isBefore(from) && !d.isAfter(to))
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    private List<HabitPerformanceResponse> bestPerforming(List<HabitPerformanceResponse> performances) {
        return performances.stream()
                .filter(p -> p.scheduled() > 0)
                .sorted(Comparator.comparing(HabitPerformanceResponse::completionPercentage).reversed()
                        .thenComparing(HabitPerformanceResponse::completed).reversed()
                        .thenComparing(HabitPerformanceResponse::currentStreak).reversed()
                        .thenComparing(HabitPerformanceResponse::habitName, String.CASE_INSENSITIVE_ORDER))
                .limit(5)
                .toList();
    }

    private List<HabitPerformanceResponse> leastConsistent(List<HabitPerformanceResponse> performances) {
        return performances.stream()
                .filter(p -> p.scheduled() > 0)
                .sorted(Comparator.comparing(HabitPerformanceResponse::consistencyPercentage)
                        .thenComparing(HabitPerformanceResponse::completionPercentage)
                        .thenComparing(HabitPerformanceResponse::habitName, String.CASE_INSENSITIVE_ORDER))
                .limit(5)
                .toList();
    }

    private boolean isScheduled(Habit habit, LocalDate date) {
        if (date.isBefore(habit.getStartDate())) return false;
        if (habit.getEndDate() != null && date.isAfter(habit.getEndDate())) return false;
        if (habit.getFrequency() == HabitFrequency.DAILY) return true;
        Set<DayOfWeek> weekdays = habit.getWeekdays();
        return weekdays != null && weekdays.contains(date.getDayOfWeek());
    }

    private record AnalyticsContext(
            UUID userId,
            ZoneId zone,
            LocalDate from,
            LocalDate to,
            List<Habit> habits,
            Map<UUID, Set<LocalDate>> completionsByHabit,
            Map<UUID, HabitStreakResponse> streaksByHabit,
            Function<String, CategoryResponse> resolveCategory
    ) {
    }

    private record DateRange(LocalDate from, LocalDate to) {
    }

    private record DayTotals(int scheduled, int completed) {
    }

    private record HabitMetrics(int scheduled, int completed, double consistency) {
    }
}
