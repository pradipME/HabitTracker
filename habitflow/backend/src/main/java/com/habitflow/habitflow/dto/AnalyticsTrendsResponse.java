package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

public record AnalyticsTrendsResponse(
        LocalDate from,
        LocalDate to,
        String timezone,
        String period,
        List<AnalyticsTrendPoint> points
) {
}
