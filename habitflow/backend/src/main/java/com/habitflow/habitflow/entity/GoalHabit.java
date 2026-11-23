package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** Explicit link table between a goal and the habits that contribute completions to it. */
@Entity
@Table(
        name = "goal_habits",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_goal_habits_goal_habit",
                columnNames = {"goal_id", "habit_id"}
        ),
        indexes = @Index(name = "idx_goal_habits_habit", columnList = "habit_id")
)
public class GoalHabit {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "goal_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_goal_habits_goal_id")
    )
    private Goal goal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "habit_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_goal_habits_habit_id")
    )
    private Habit habit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected GoalHabit() {
        // Required by JPA.
    }

    public GoalHabit(Goal goal, Habit habit) {
        this.id = UUID.randomUUID();
        this.goal = goal;
        this.habit = habit;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public Goal getGoal() {
        return goal;
    }

    public Habit getHabit() {
        return habit;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
