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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** A reusable routine owned by exactly one authenticated user. */
@Entity
@Table(
        name = "habits",
        uniqueConstraints = @UniqueConstraint(name = "uk_habits_user_name", columnNames = {"user_id", "name"}),
        indexes = {
                @Index(name = "idx_habits_user_status", columnList = "user_id, status"),
                @Index(name = "idx_habits_user_category", columnList = "user_id, category"),
                @Index(name = "idx_habits_user_created_at", columnList = "user_id, created_at")
        }
)
public class Habit {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_habits_user_id")
    )
    private User user;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    /** Built-in value (e.g. HEALTH) or the UUID of a custom category owned by the user. */
    @Column(name = "category", nullable = false, length = 120)
    private String category;

    @Column(name = "icon", nullable = false, length = 40)
    private String icon;

    @Column(name = "color", nullable = false, length = 7)
    private String color;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency", nullable = false, length = 20)
    private HabitFrequency frequency;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "habit_weekdays",
            joinColumns = @JoinColumn(name = "habit_id", foreignKey = @ForeignKey(name = "fk_habit_weekdays_habit_id")),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_habit_weekdays",
                    columnNames = {"habit_id", "weekday"}
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "weekday", nullable = false, length = 10)
    private Set<DayOfWeek> weekdays = new LinkedHashSet<>();

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private HabitStatus status = HabitStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Habit() {
        // Required by JPA.
    }

    public Habit(
            User user,
            String name,
            String description,
            String category,
            String icon,
            String color,
            HabitFrequency frequency,
            Collection<DayOfWeek> weekdays,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.status = HabitStatus.ACTIVE;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        updateDetails(name, description, category, icon, color, frequency, weekdays, startDate, endDate);
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public String getIcon() {
        return icon;
    }

    public String getColor() {
        return color;
    }

    public HabitFrequency getFrequency() {
        return frequency;
    }

    public Set<DayOfWeek> getWeekdays() {
        return weekdays;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public HabitStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String name,
            String description,
            String category,
            String icon,
            String color,
            HabitFrequency frequency,
            Collection<DayOfWeek> weekdays,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.icon = icon;
        this.color = color;
        this.frequency = frequency;
        this.startDate = startDate;
        this.endDate = endDate;
        replaceWeekdays(weekdays);
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public void setStatus(HabitStatus status) {
        this.status = status;
    }

    private void replaceWeekdays(Collection<DayOfWeek> weekdays) {
        this.weekdays.clear();
        if (weekdays != null && !weekdays.isEmpty()) {
            this.weekdays.addAll(new TreeSet<>(weekdays));
        }
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (status == null) {
            status = HabitStatus.ACTIVE;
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
        if (!(other instanceof Habit habit)) {
            return false;
        }
        return id != null && id.equals(habit.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
