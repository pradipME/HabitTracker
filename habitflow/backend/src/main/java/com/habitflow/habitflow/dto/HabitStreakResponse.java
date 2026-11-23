package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Calculated streak statistics for one habit, derived from HabitLog records. */
public record HabitStreakResponse(
        UUID habitId,
        String habitName,
        String habitIcon,
        String habitColor,
        String categoryName,
        String status,
        int currentStreak,
        int longestStreak,
        int totalCompletions,
        double consistencyPercentage,
        LocalDate lastCompletionDate,
        LocalDate bestStreakStartDate,
        LocalDate bestStreakEndDate
) {
}
