package com.habitflow.habitflow.dto;

import java.util.UUID;

/** A habit contributing real completions to a goal. */
public record GoalHabitResponse(
        UUID habitId,
        String habitName,
        String habitIcon,
        String habitColor,
        String categoryName,
        String status
) {
}
