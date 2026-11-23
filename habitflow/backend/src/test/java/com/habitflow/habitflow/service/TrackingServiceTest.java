package com.habitflow.habitflow.service;

import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.DuplicateCompletionException;
import com.habitflow.habitflow.gamification.AchievementEngine;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TrackingServiceTest {

    @Test
    void completeHabitUsesOwnerScopedDuplicateCheck() {
        UUID userId = UUID.randomUUID();
        User user = new User("Alex Morgan", "alex@example.com", "hash");
        Habit habit = new Habit(
                user, "Daily walk", null, "HEALTH", "target", "#6C5CE7",
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 1, 1), null
        );
        LocalDate date = LocalDate.of(2026, 11, 23);
        Clock clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);

        UserRepository userRepository = mock(UserRepository.class);
        HabitRepository habitRepository = mock(HabitRepository.class);
        HabitLogRepository habitLogRepository = mock(HabitLogRepository.class);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(habitRepository.findByIdAndUserId(habit.getId(), userId)).thenReturn(Optional.of(habit));
        when(habitLogRepository.existsByHabitIdAndUserIdAndCompletionDate(habit.getId(), userId, date))
                .thenReturn(true);

        TrackingService service = new TrackingService(
                habitRepository,
                habitLogRepository,
                userRepository,
                mock(CategoryService.class),
                mock(GoalService.class),
                mock(AchievementEngine.class),
                clock
        );

        assertThatThrownBy(() -> service.completeHabit(userId, habit.getId(), date))
                .isInstanceOf(DuplicateCompletionException.class);
        verify(habitLogRepository, never()).existsByHabitIdAndCompletionDate(any(), any());
        verify(habitLogRepository, never()).saveAndFlush(any());
    }
}
