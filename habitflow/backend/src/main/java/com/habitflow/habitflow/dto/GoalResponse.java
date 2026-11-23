package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.GoalStatus;
import com.habitflow.habitflow.entity.GoalType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** A goal with progress derived from real HabitLog records, never from client input. */
public record GoalResponse(
        UUID id,
        String title,
        String description,
        GoalType goalType,
        int targetValue,
        int currentProgress,
        double progressPercentage,
        LocalDate startDate,
        LocalDate deadline,
        GoalStatus status,
        boolean overdue,
        Long daysRemaining,
        String timezone,
        List<GoalHabitResponse> habits,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
