package com.habitflow.habitflow.dto;

import java.time.LocalDate;

/** One bucket in a daily/weekly/monthly analytics trend. */
public record AnalyticsTrendPoint(
        String label,
        LocalDate periodStart,
        LocalDate periodEnd,
        int scheduled,
        int completed,
        int missed,
        double completionPercentage
) {
}
