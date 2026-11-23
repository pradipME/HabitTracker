package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.Goal;
import com.habitflow.habitflow.entity.GoalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Goal storage. Every query used by the API includes the owner id. */
public interface GoalRepository extends JpaRepository<Goal, UUID> {

    Optional<Goal> findByIdAndUserId(UUID id, UUID userId);

    List<Goal> findAllByUserId(UUID userId);

    List<Goal> findAllByUserIdAndStatus(UUID userId, GoalStatus status);

    /** Fetch active deadlines with their owner so scheduler threads never touch lazy proxies. */
    @Query("select g from Goal g join fetch g.user where g.status = :status and g.deadline is not null")
    List<Goal> findAllWithOwnerByStatusAndDeadlineNotNull(@Param("status") GoalStatus status);

    /** Only the goals actually linked to one habit, with collections needed by the refresher. */
    @Query("select distinct g from Goal g join fetch g.habits join fetch g.user "
            + "where g.user.id = :userId and exists "
            + "(select 1 from GoalHabit gh where gh.goal = g and gh.habit.id = :habitId)")
    List<Goal> findAllByUserIdAndHabitId(@Param("userId") UUID userId, @Param("habitId") UUID habitId);
}
