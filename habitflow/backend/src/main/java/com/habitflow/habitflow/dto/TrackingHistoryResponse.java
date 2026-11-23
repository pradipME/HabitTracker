package com.habitflow.habitflow.dto;

import java.time.LocalDate;
import java.util.List;

/** Date-keyed completion history ready for the Phase 9 calendar. */
public record TrackingHistoryResponse(
        LocalDate from,
        LocalDate to,
        String timezone,
        List<DailyHistoryEntry> days
) {
}
