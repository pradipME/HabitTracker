package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.HabitReminder;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

/** API view of a persisted habit reminder. */
public record ReminderResponse(
        UUID id,
        UUID userId,
        UUID habitId,
        String habitName,
        String habitStatus,
        LocalTime reminderTime,
        Set<DayOfWeek> weekdays,
        boolean enabled,
        String timezone,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ReminderResponse from(HabitReminder reminder) {
        return new ReminderResponse(
                reminder.getId(),
                reminder.getUser().getId(),
                reminder.getHabit().getId(),
                reminder.getHabit().getName(),
                reminder.getHabit().getStatus().name(),
                reminder.getReminderTime(),
                reminder.getWeekdays(),
                reminder.isEnabled(),
                reminder.getTimezone(),
                reminder.getCreatedAt(),
                reminder.getUpdatedAt()
        );
    }
}
