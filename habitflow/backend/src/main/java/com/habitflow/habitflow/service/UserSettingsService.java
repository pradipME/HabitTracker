package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.UpdateSettingsRequest;
import com.habitflow.habitflow.dto.UserSettingsResponse;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.entity.UserSettings;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.repository.UserSettingsRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/** Persists each user's preferences in their own settings row. */
@Service
@Transactional
public class UserSettingsService {

    private final UserRepository userRepository;
    private final UserSettingsRepository settingsRepository;

    public UserSettingsService(UserRepository userRepository, UserSettingsRepository settingsRepository) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
    }

    public UserSettingsResponse getSettings(UUID userId) {
        return UserSettingsResponse.from(findOrCreate(userId));
    }

    public UserSettingsResponse updateSettings(UUID userId, UpdateSettingsRequest request) {
        String timezone = TimezoneValidator.validate(request.timezone());
        UserSettings settings = findOrCreate(userId);
        settings.update(
                request.theme().toLowerCase(Locale.ROOT),
                timezone,
                request.notificationsEnabled(),
                request.emailNotifications(),
                request.dailyReminder(),
                request.weeklySummary()
        );
        settingsRepository.saveAndFlush(settings);

        // Keep the profile timezone in step with the preference shown on the settings page.
        User user = userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        user.updateProfile(user.getFullName(), user.getEmail(), timezone);
        userRepository.saveAndFlush(user);

        return UserSettingsResponse.from(settings);
    }

    private UserSettings findOrCreate(UUID userId) {
        // Guards against orphan settings for ids that no longer exist.
        User user = userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        return settingsRepository.findById(userId)
                .orElseGet(() -> settingsRepository.save(new UserSettings(userId, user.getTimezone())));
    }
}
