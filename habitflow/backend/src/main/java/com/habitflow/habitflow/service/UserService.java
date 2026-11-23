package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.AvatarResponse;
import com.habitflow.habitflow.dto.ChangePasswordRequest;
import com.habitflow.habitflow.dto.UpdateProfileRequest;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.entity.UserSettings;
import com.habitflow.habitflow.exception.AvatarNotFoundException;
import com.habitflow.habitflow.exception.DuplicateEmailException;
import com.habitflow.habitflow.exception.IncorrectPasswordException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.repository.UserSettingsRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.UUID;

/** Profile, avatar and password operations scoped to the authenticated user id. */
@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final UserSettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final AvatarStorageService avatarStorage;

    public UserService(
            UserRepository userRepository,
            UserSettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder,
            AvatarStorageService avatarStorage
    ) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.avatarStorage = avatarStorage;
    }

    public record AvatarFile(byte[] bytes, String contentType) {
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        return UserProfileResponse.from(findUser(userId));
    }

    public UserProfileResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = findUser(userId);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, userId)) {
            throw new DuplicateEmailException();
        }
        String timezone = TimezoneValidator.validate(request.timezone());

        user.updateProfile(request.fullName().trim(), email, timezone);

        UserSettings settings = settingsRepository.findById(userId)
                .orElseGet(() -> new UserSettings(userId, timezone));
        settings.update(
                settings.getTheme(),
                timezone,
                settings.isNotificationsEnabled(),
                settings.isEmailNotifications(),
                settings.isDailyReminder(),
                settings.isWeeklySummary()
        );
        settingsRepository.save(settings);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateEmailException();
        }
        return UserProfileResponse.from(user);
    }

    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new IncorrectPasswordException();
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
    }

    public AvatarResponse uploadAvatar(UUID userId, MultipartFile file) {
        User user = findUser(userId);
        AvatarStorageService.StoredAvatar stored = avatarStorage.store(userId, file);
        String previousFileName = user.getAvatarFileName();

        user.setAvatar(AvatarStorageService.AVATAR_URL, stored.fileName(), stored.contentType());
        userRepository.saveAndFlush(user);
        if (previousFileName != null && !previousFileName.equals(stored.fileName())) {
            avatarStorage.delete(previousFileName);
        }
        return new AvatarResponse(AvatarStorageService.AVATAR_URL);
    }

    @Transactional(readOnly = true)
    public AvatarFile getAvatar(UUID userId) {
        User user = findUser(userId);
        if (user.getAvatarFileName() == null) {
            throw new AvatarNotFoundException();
        }
        return new AvatarFile(
                avatarStorage.read(user.getAvatarFileName()),
                user.getAvatarContentType() == null ? "application/octet-stream" : user.getAvatarContentType()
        );
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }
}
