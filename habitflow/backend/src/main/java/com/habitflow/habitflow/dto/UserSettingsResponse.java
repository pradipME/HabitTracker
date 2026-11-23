package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.UserSettings;

/** Persistent preferences for the current user only. */
public record UserSettingsResponse(
        String theme,
        String timezone,
        boolean notificationsEnabled,
        boolean emailNotifications,
        boolean dailyReminder,
        boolean weeklySummary
) {
    public static UserSettingsResponse from(UserSettings settings) {
        return new UserSettingsResponse(
                settings.getTheme(),
                settings.getTimezone(),
                settings.isNotificationsEnabled(),
                settings.isEmailNotifications(),
                settings.isDailyReminder(),
                settings.isWeeklySummary()
        );
    }
}
