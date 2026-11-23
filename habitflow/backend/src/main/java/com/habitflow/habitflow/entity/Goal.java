package com.habitflow.habitflow.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** A user-defined target measured from real HabitLog completions. */
@Entity
@Table(
        name = "goals",
        indexes = {
                @Index(name = "idx_goals_user_status", columnList = "user_id, status"),
                @Index(name = "idx_goals_user_deadline", columnList = "user_id, deadline"),
                @Index(name = "idx_goals_status_deadline", columnList = "status, deadline")
        }
)
public class Goal {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_goals_user_id")
    )
    private User user;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "goal_type", nullable = false, length = 20)
    private GoalType goalType;

    @Column(name = "target_value", nullable = false)
    private int targetValue;

    /**
     * Cached snapshot of the progress calculated from HabitLog records.
     * Never accepted from a request; GoalService refreshes it on reads and on tracking changes.
     */
    @Column(name = "current_progress", nullable = false)
    private int currentProgress;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "deadline")
    private LocalDate deadline;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private GoalStatus status = GoalStatus.ACTIVE;

    @OneToMany(mappedBy = "goal", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<GoalHabit> habits = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Goal() {
        // Required by JPA.
    }

    public Goal(
            User user,
            String title,
            String description,
            GoalType goalType,
            int targetValue,
            LocalDate startDate,
            LocalDate deadline
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.goalType = goalType;
        this.status = GoalStatus.ACTIVE;
        this.currentProgress = 0;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        updateDetails(title, description, goalType, targetValue, startDate, deadline);
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public GoalType getGoalType() {
        return goalType;
    }

    public int getTargetValue() {
        return targetValue;
    }

    public int getCurrentProgress() {
        return currentProgress;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public GoalStatus getStatus() {
        return status;
    }

    public List<GoalHabit> getHabits() {
        return habits;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String title,
            String description,
            GoalType goalType,
            int targetValue,
            LocalDate startDate,
            LocalDate deadline
    ) {
        this.title = title;
        this.description = description;
        this.goalType = goalType;
        this.targetValue = targetValue;
        this.startDate = startDate;
        this.deadline = deadline;
    }

    /** Replaces the linked habits, preserving the collection managed by JPA. */
    public void replaceHabits(Collection<GoalHabit> links) {
        this.habits.clear();
        if (links != null) {
            this.habits.addAll(links);
        }
    }

    public void addHabit(GoalHabit link) {
        this.habits.add(link);
    }

    public void setCurrentProgress(int currentProgress) {
        this.currentProgress = currentProgress;
    }

    public void setStatus(GoalStatus status) {
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (status == null) {
            status = GoalStatus.ACTIVE;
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
        if (!(other instanceof Goal goal)) {
            return false;
        }
        return id != null && id.equals(goal.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
