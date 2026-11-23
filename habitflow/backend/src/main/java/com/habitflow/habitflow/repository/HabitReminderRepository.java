package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.HabitReminder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitReminderRepository extends JpaRepository<HabitReminder, UUID> {

    Optional<HabitReminder> findByIdAndUserId(UUID id, UUID userId);

    List<HabitReminder> findAllByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Removes dependent reminders before a habit is hard-deleted. */
    void deleteAllByHabitId(UUID habitId);

    @EntityGraph(attributePaths = {"user", "habit", "weekdays"})
    List<HabitReminder> findAllByEnabledTrue();
}
