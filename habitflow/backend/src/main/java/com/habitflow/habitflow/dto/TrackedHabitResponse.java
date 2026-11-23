package com.habitflow.habitflow.dto;

/** A scheduled habit and its completion state for one calendar date. */
public record TrackedHabitResponse(
        HabitResponse habit,
        boolean completed,
        HabitLogResponse log
) {
}
