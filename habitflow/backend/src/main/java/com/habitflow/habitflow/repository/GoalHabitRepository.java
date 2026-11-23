package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.GoalHabit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Link-table storage; supports cleanup when a habit is deleted. */
public interface GoalHabitRepository extends JpaRepository<GoalHabit, UUID> {

    List<GoalHabit> findAllByGoalId(UUID goalId);

    void deleteAllByHabitId(UUID habitId);
}
