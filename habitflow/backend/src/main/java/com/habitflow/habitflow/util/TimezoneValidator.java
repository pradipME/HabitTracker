package com.habitflow.habitflow.util;

import com.habitflow.habitflow.exception.InvalidSettingException;

import java.time.DateTimeException;
import java.time.ZoneId;

/** Shared validation so profile and settings timezones stay consistent. */
public final class TimezoneValidator {

    private TimezoneValidator() {
    }

    public static String validate(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            throw new InvalidSettingException("Timezone is required.");
        }
        try {
            return ZoneId.of(timezone.trim()).getId();
        } catch (DateTimeException exception) {
            throw new InvalidSettingException("Invalid timezone: " + timezone);
        }
    }
}
