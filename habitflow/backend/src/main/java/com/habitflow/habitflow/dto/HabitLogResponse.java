package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.HabitLog;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** A stored completion. Timestamps are wall-clock values in the user's timezone. */
public record HabitLogResponse(
        UUID id,
        UUID habitId,
        String habitName,
        String habitIcon,
        String habitColor,
        String categoryName,
        LocalDate completionDate,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static HabitLogResponse from(HabitLog log, CategoryResponse category) {
        return new HabitLogResponse(
                log.getId(),
                log.getHabit().getId(),
                log.getHabit().getName(),
                log.getHabit().getIcon(),
                log.getHabit().getColor(),
                category.name(),
                log.getCompletionDate(),
                log.getCompletedAt(),
                log.getCreatedAt(),
                log.getUpdatedAt()
        );
    }
}
