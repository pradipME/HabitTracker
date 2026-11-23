package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Per-habit performance over a selected date range. */
public record HabitPerformanceResponse(
        UUID habitId,
        String habitName,
        String habitIcon,
        String habitColor,
        String categoryName,
        String status,
        int scheduled,
        int completed,
        int missed,
        double completionPercentage,
        double consistencyPercentage,
        int currentStreak,
        int longestStreak,
        LocalDate lastCompletionDate
) {
}
