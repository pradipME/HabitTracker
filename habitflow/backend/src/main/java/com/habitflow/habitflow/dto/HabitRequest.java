package com.habitflow.habitflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.util.HabitOptions;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** Create/update payload. The owning user always comes from the JWT, never from the body. */
public record HabitRequest(
        @NotBlank(message = "Habit name is required.")
        @Size(max = 120, message = "Habit name must be 120 characters or fewer.")
        String name,

        @Size(max = 500, message = "Description must be 500 characters or fewer.")
        String description,

        @NotBlank(message = "Choose a category.")
        @Size(max = 120, message = "Invalid category.")
        String category,

        @NotBlank(message = "Choose an icon.")
        @Pattern(regexp = HabitOptions.ICON_PATTERN, message = "Unsupported icon.")
        String icon,

        @NotBlank(message = "Choose a color.")
        @Pattern(regexp = HabitOptions.COLOR_PATTERN, message = "Color must be a hex value such as #6C5CE7.")
        String color,

        @NotNull(message = "Choose a frequency.")
        HabitFrequency frequency,

        Set<DayOfWeek> weekdays,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        LocalDate endDate
) {
    @JsonIgnore
    @AssertTrue(message = "End date must be on or after the start date.")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }

    @JsonIgnore
    @AssertTrue(message = "Choose at least one weekday for weekly and custom habits.")
    public boolean isWeekdaySelectionValid() {
        return frequency == HabitFrequency.DAILY || (weekdays != null && !weekdays.isEmpty());
    }
}
