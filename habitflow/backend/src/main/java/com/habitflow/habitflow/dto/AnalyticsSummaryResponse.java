package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

public record AnalyticsSummaryResponse(
        LocalDate from,
        LocalDate to,
        String timezone,
        AnalyticsOverviewResponse overview,
        List<AnalyticsTrendPoint> dailyTrend,
        List<AnalyticsTrendPoint> weeklyTrend,
        List<AnalyticsTrendPoint> monthlyTrend,
        List<HabitPerformanceResponse> bestPerforming,
        List<HabitPerformanceResponse> leastConsistent
) {
}
