package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

/** Progress for one date. Archived and unscheduled habits are never counted. */
public record DailyProgressResponse(
        LocalDate date,
        String timezone,
        int totalScheduled,
        int completed,
        int pending,
        double percentage,
        List<TrackedHabitResponse> habits,
        List<HabitLogResponse> completions
) {
}
