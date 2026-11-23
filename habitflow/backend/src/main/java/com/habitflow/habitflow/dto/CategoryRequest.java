package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.util.HabitOptions;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Custom category payload. The owner is always derived from the JWT. */
public record CategoryRequest(
        @NotBlank(message = "Category name is required.")
        @Size(max = 60, message = "Category name must be 60 characters or fewer.")
        String name,

        @NotBlank(message = "Choose an icon.")
        @Pattern(regexp = HabitOptions.ICON_PATTERN, message = "Unsupported icon.")
        String icon,

        @NotBlank(message = "Choose a color.")
        @Pattern(regexp = HabitOptions.COLOR_PATTERN, message = "Color must be a hex value such as #6C5CE7.")
        String color
) {
}
