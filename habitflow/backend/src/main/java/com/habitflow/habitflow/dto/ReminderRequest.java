package com.habitflow.habitflow.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/** Client payload for a server-side habit reminder; timezone defaults to the account timezone. */
public record ReminderRequest(
        @NotNull(message = "Habit is required.")
        UUID habitId,

        @NotNull(message = "Reminder time is required.")
        LocalTime reminderTime,

        Set<DayOfWeek> weekdays,

        @NotNull(message = "Enabled status is required.")
        Boolean enabled,

        @Size(max = 100, message = "Timezone must be 100 characters or fewer.")
        String timezone
) {
}
