package com.habitflow.habitflow.util;

import com.habitflow.habitflow.entity.HabitFrequency;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

/** Single source of truth for human-readable schedule text. Mirrored by the frontend helper. */
public final class ScheduleSummary {

    private static final DateTimeFormatter END_DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private ScheduleSummary() {
    }

    public static String describe(
            HabitFrequency frequency,
            Collection<DayOfWeek> weekdays,
            LocalDate endDate
    ) {
        StringBuilder summary = new StringBuilder();
        if (frequency == HabitFrequency.DAILY) {
            summary.append("Every day");
        } else {
            String prefix = frequency == HabitFrequency.WEEKLY ? "Weekly on " : "Custom days: ";
            if (weekdays == null || weekdays.isEmpty()) {
                summary.append(prefix).append("no days selected");
            } else {
                String days = weekdays.stream()
                        .sorted()
                        .map(day -> day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                        .collect(Collectors.joining(", "));
                summary.append(prefix).append(days);
            }
        }
        if (endDate != null) {
            summary.append(" · until ").append(endDate.format(END_DATE_FORMAT));
        }
        return summary.toString();
    }
}
