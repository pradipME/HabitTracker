package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

/** Calendar-friendly daily summary without full habit definitions. */
public record DailyHistoryEntry(
        LocalDate date,
        int totalScheduled,
        int completed,
        int pending,
        double percentage,
        List<HabitLogResponse> completions
) {
}
