package com.habitflow.habitflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.habitflow.habitflow.entity.GoalType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Create/update payload. Owner, progress and status are never accepted from the body. */
public record GoalRequest(
        @NotBlank(message = "Goal title is required.")
        @Size(max = 120, message = "Goal title must be 120 characters or fewer.")
        String title,

        @Size(max = 500, message = "Description must be 500 characters or fewer.")
        String description,

        @NotNull(message = "Choose a goal type.")
        GoalType goalType,

        @NotNull(message = "Target value is required.")
        @Min(value = 1, message = "Target value must be at least 1.")
        Integer targetValue,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        LocalDate deadline,

        @NotEmpty(message = "Link at least one habit to measure progress.")
        List<UUID> habitIds
) {
    @JsonIgnore
    @AssertTrue(message = "Deadline must be on or after the start date.")
    public boolean isDateRangeValid() {
        return startDate == null || deadline == null || !deadline.isBefore(startDate);
    }

    @JsonIgnore
    @AssertTrue(message = "Custom goals require a deadline.")
    public boolean isCustomGoalValid() {
        return goalType != GoalType.CUSTOM || deadline != null;
    }

    @JsonIgnore
    @AssertTrue(message = "Link each habit at most once.")
    public boolean isHabitIdsUnique() {
        return habitIds == null || habitIds.stream().distinct().count() == habitIds.size();
    }

    @JsonIgnore
    @AssertTrue(message = "Invalid habit identifier.")
    public boolean isHabitIdsPresent() {
        return habitIds == null || habitIds.stream().allMatch(id -> id != null);
    }
}
