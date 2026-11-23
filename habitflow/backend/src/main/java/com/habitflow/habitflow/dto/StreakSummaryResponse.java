package com.habitflow.habitflow.dto;

import java.util.List;

/** Aggregate streak stats across all habits owned by the user. */
public record StreakSummaryResponse(
        int totalHabits,
        int habitsWithActiveStreak,
        int totalCurrentStreakDays,
        int longestStreak,
        int totalCompletions,
        double averageConsistencyPercentage,
        List<HabitStreakResponse> habits
) {
}
