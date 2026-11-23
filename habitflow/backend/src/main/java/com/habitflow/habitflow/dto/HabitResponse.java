package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.util.ScheduleSummary;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Public habit shape. Never exposes the owning user's account details. */
public record HabitResponse(
        UUID id,
        String name,
        String description,
        String category,
        String categoryName,
        String categoryIcon,
        String categoryColor,
        String icon,
        String color,
        HabitFrequency frequency,
        List<DayOfWeek> weekdays,
        String scheduleSummary,
        LocalDate startDate,
        LocalDate endDate,
        HabitStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static HabitResponse from(Habit habit, CategoryResponse category) {
        List<DayOfWeek> weekdays = habit.getWeekdays().stream().sorted().toList();
        return new HabitResponse(
                habit.getId(),
                habit.getName(),
                habit.getDescription(),
                category.id(),
                category.name(),
                category.icon(),
                category.color(),
                habit.getIcon(),
                habit.getColor(),
                habit.getFrequency(),
                weekdays,
                ScheduleSummary.describe(habit.getFrequency(), weekdays, habit.getEndDate()),
                habit.getStartDate(),
                habit.getEndDate(),
                habit.getStatus(),
                habit.getCreatedAt(),
                habit.getUpdatedAt()
        );
    }
}
