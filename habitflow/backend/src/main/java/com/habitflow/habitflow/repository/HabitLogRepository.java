package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.HabitLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** User-scoped completion storage. Every query used by the API includes the owner id. */
public interface HabitLogRepository extends JpaRepository<HabitLog, UUID> {

    Optional<HabitLog> findByHabitIdAndUserIdAndCompletionDate(
            UUID habitId, UUID userId, LocalDate completionDate
    );

    List<HabitLog> findAllByUserIdAndCompletionDateOrderByCompletedAtDesc(
            UUID userId, LocalDate completionDate
    );

    List<HabitLog> findAllByHabitIdAndUserIdOrderByCompletionDateDesc(UUID habitId, UUID userId);

    List<HabitLog> findAllByUserIdOrderByCompletionDateAsc(UUID userId);

    List<HabitLog> findAllByUserIdAndCompletionDateBetweenOrderByCompletionDateAscCompletedAtAsc(
            UUID userId, LocalDate from, LocalDate to
    );

    /** Batch fetch used by the goals progress engine; avoids one query per linked habit. */
    List<HabitLog> findAllByUserIdAndHabitIdInAndCompletionDateBetween(
            UUID userId, Collection<UUID> habitIds, LocalDate from, LocalDate to
    );

    boolean existsByHabitIdAndCompletionDate(UUID habitId, LocalDate completionDate);

    /** User-scoped variant used by the reminder engine to skip already completed habits. */
    boolean existsByHabitIdAndUserIdAndCompletionDate(UUID habitId, UUID userId, LocalDate completionDate);

    void deleteAllByHabitIdAndUserId(UUID habitId, UUID userId);
}
