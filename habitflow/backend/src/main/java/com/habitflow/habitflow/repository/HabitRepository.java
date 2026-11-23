package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitRepository extends JpaRepository<Habit, UUID>, JpaSpecificationExecutor<Habit> {

    Optional<Habit> findByIdAndUserId(UUID id, UUID userId);

    List<Habit> findAllByUserIdAndCategory(UUID userId, String category);

    List<Habit> findAllByUserIdAndStatus(UUID userId, HabitStatus status);

    List<Habit> findAllByUserId(UUID userId);

    boolean existsByUserIdAndNameIgnoreCase(UUID userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndIdNot(UUID userId, String name, UUID id);
}
