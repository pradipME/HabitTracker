package com.habitflow.habitflow.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** User-configured server-side reminder for one habit in the user's chosen timezone. */
@Entity
@Table(
        name = "habit_reminders",
        indexes = {
                @Index(name = "idx_habit_reminders_user", columnList = "user_id"),
                @Index(name = "idx_habit_reminders_habit", columnList = "habit_id"),
                @Index(name = "idx_habit_reminders_user_created_at", columnList = "user_id, created_at"),
                @Index(name = "idx_habit_reminders_enabled", columnList = "enabled")
        }
)
public class HabitReminder {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_habit_reminders_user_id")
    )
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "habit_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_habit_reminders_habit_id")
    )
    private Habit habit;

    @Column(name = "reminder_time", nullable = false)
    private LocalTime reminderTime;

    /** Empty set means every day; otherwise delivery is limited to these weekdays. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "habit_reminder_weekdays",
            joinColumns = @JoinColumn(
                    name = "reminder_id",
                    foreignKey = @ForeignKey(name = "fk_reminder_weekdays_reminder_id")
            ),
            uniqueConstraints = @jakarta.persistence.UniqueConstraint(
                    name = "uk_reminder_weekdays",
                    columnNames = {"reminder_id", "weekday"}
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "weekday", nullable = false, length = 10)
    private Set<DayOfWeek> weekdays = new LinkedHashSet<>();

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "timezone", nullable = false, length = 100)
    private String timezone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected HabitReminder() {
        // Required by JPA.
    }

    public HabitReminder(
            User user,
            Habit habit,
            LocalTime reminderTime,
            Collection<DayOfWeek> weekdays,
            boolean enabled,
            String timezone,
            LocalDateTime now
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.habit = habit;
        this.createdAt = now;
        this.updatedAt = now;
        update(reminderTime, weekdays, enabled, timezone, now);
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Habit getHabit() {
        return habit;
    }

    public LocalTime getReminderTime() {
        return reminderTime;
    }

    public Set<DayOfWeek> getWeekdays() {
        return weekdays;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getTimezone() {
        return timezone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void update(
            LocalTime reminderTime,
            Collection<DayOfWeek> weekdays,
            boolean enabled,
            String timezone,
            LocalDateTime now
    ) {
        this.reminderTime = reminderTime;
        this.weekdays.clear();
        if (weekdays != null && !weekdays.isEmpty()) {
            this.weekdays.addAll(new TreeSet<>(weekdays));
        }
        this.enabled = enabled;
        this.timezone = timezone;
        this.updatedAt = now;
    }

    public void setEnabled(boolean enabled, LocalDateTime now) {
        this.enabled = enabled;
        this.updatedAt = now;
    }
}
