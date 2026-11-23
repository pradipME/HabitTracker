package com.habitflow.habitflow.dto;

import java.time.LocalDate;

/** Aggregate analytics for a user over a date range, calculated from real tracking records. */
public record AnalyticsOverviewResponse(
        LocalDate from,
        LocalDate to,
        String timezone,
        int totalScheduledHabits,
        int totalCompletedHabits,
        int totalMissedHabits,
        double overallCompletionPercentage,
        double averageConsistencyPercentage,
        int totalCompletionCount,
        int activeHabits,
        int archivedHabits
) {
}
