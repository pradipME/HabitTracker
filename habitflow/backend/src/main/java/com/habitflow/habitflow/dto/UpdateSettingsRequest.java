package com.habitflow.habitflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Full settings replacement payload; every preference is required. */
public record UpdateSettingsRequest(
        @NotBlank(message = "Theme is required.")
        @Pattern(regexp = "dark|light", message = "Theme must be 'dark' or 'light'.")
        String theme,

        @NotBlank(message = "Timezone is required.")
        @Size(max = 100, message = "Timezone must be 100 characters or fewer.")
        String timezone,

        @NotNull(message = "Notifications preference is required.")
        Boolean notificationsEnabled,

        @NotNull(message = "Email notification preference is required.")
        Boolean emailNotifications,

        @NotNull(message = "Daily reminder preference is required.")
        Boolean dailyReminder,

        @NotNull(message = "Weekly summary preference is required.")
        Boolean weeklySummary
) {
}
