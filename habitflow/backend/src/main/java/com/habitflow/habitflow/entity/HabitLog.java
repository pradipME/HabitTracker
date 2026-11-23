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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** One completion of one habit on one calendar day, scoped to the owning user. */
@Entity
@Table(
        name = "habit_logs",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_habit_logs_habit_date",
                columnNames = {"habit_id", "completion_date"}
        ),
        indexes = {
                @Index(name = "idx_habit_logs_user_date", columnList = "user_id, completion_date"),
                @Index(name = "idx_habit_logs_user_habit", columnList = "user_id, habit_id")
        }
)
public class HabitLog {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "habit_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_habit_logs_habit_id")
    )
    private Habit habit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_habit_logs_user_id")
    )
    private User user;

    /** Calendar date in the owning user's timezone. */
    @Column(name = "completion_date", nullable = false)
    private LocalDate completionDate;

    /** Wall-clock completion time in the owning user's timezone. */
    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected HabitLog() {
        // Required by JPA.
    }

    public HabitLog(
            Habit habit,
            User user,
            LocalDate completionDate,
            LocalDateTime completedAt,
            LocalDateTime auditTimestamp
    ) {
        this.id = UUID.randomUUID();
        this.habit = habit;
        this.user = user;
        this.completionDate = completionDate;
        this.completedAt = completedAt;
        LocalDateTime now = auditTimestamp == null ? LocalDateTime.now() : auditTimestamp;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public Habit getHabit() {
        return habit;
    }

    public User getUser() {
        return user;
    }

    public LocalDate getCompletionDate() {
        return completionDate;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof HabitLog log)) {
            return false;
        }
        return id != null && id.equals(log.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
