package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.ReminderRequest;
import com.habitflow.habitflow.dto.ReminderResponse;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitReminder;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.ReminderNotFoundException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.HabitReminderRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.util.TimezoneValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** CRUD for database-backed habit reminders; every lookup is scoped to the JWT user id. */
@Service
@Transactional
public class ReminderService {

    private final HabitReminderRepository reminderRepository;
    private final HabitRepository habitRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public ReminderService(
            HabitReminderRepository reminderRepository,
            HabitRepository habitRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.reminderRepository = reminderRepository;
        this.habitRepository = habitRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> list(UUID userId) {
        return reminderRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(ReminderResponse::from)
                .toList();
    }

    public ReminderResponse create(UUID userId, ReminderRequest request) {
        User user = requireUser(userId);
        Habit habit = requireHabit(userId, request.habitId());
        String timezone = resolveTimezone(user, request.timezone());
        HabitReminder reminder = new HabitReminder(
                user,
                habit,
                request.reminderTime(),
                request.weekdays(),
                Boolean.TRUE.equals(request.enabled()),
                timezone,
                LocalDateTime.now(clock)
        );
        return ReminderResponse.from(reminderRepository.saveAndFlush(reminder));
    }

    public ReminderResponse update(UUID userId, UUID reminderId, ReminderRequest request) {
        HabitReminder reminder = requireOwned(userId, reminderId);
        User user = reminder.getUser();
        Habit habit = requireHabit(userId, request.habitId());
        // The habit reference is intentionally immutable; delete and recreate to change it.
        if (!reminder.getHabit().getId().equals(habit.getId())) {
            throw new com.habitflow.habitflow.exception.InvalidSettingException(
                    "A reminder's habit cannot be changed. Delete it and create a new one."
            );
        }
        reminder.update(
                request.reminderTime(),
                request.weekdays(),
                Boolean.TRUE.equals(request.enabled()),
                resolveTimezone(user, request.timezone()),
                LocalDateTime.now(clock)
        );
        return ReminderResponse.from(reminderRepository.saveAndFlush(reminder));
    }

    public ReminderResponse toggle(UUID userId, UUID reminderId, boolean enabled) {
        HabitReminder reminder = requireOwned(userId, reminderId);
        reminder.setEnabled(enabled, LocalDateTime.now(clock));
        return ReminderResponse.from(reminderRepository.save(reminder));
    }

    public void delete(UUID userId, UUID reminderId) {
        reminderRepository.delete(requireOwned(userId, reminderId));
    }

    private String resolveTimezone(User user, String requested) {
        if (requested == null || requested.isBlank()) {
            return TimezoneValidator.validate(user.getTimezone());
        }
        return TimezoneValidator.validate(requested);
    }

    private Habit requireHabit(UUID userId, UUID habitId) {
        if (habitId == null) {
            throw new com.habitflow.habitflow.exception.HabitNotFoundException();
        }
        return habitRepository.findByIdAndUserId(habitId, userId)
                .orElseThrow(com.habitflow.habitflow.exception.HabitNotFoundException::new);
    }

    private HabitReminder requireOwned(UUID userId, UUID reminderId) {
        return reminderRepository.findByIdAndUserId(reminderId, userId)
                .orElseThrow(ReminderNotFoundException::new);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }
}
