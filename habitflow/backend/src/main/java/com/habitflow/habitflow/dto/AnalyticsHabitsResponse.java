package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

public record AnalyticsHabitsResponse(
        LocalDate from,
        LocalDate to,
        String timezone,
        List<HabitPerformanceResponse> habits,
        List<HabitPerformanceResponse> bestPerforming,
        List<HabitPerformanceResponse> leastConsistent
) {
}
