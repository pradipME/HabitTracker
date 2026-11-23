package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** Predefined, seed-managed achievement definition. Definitions are shared by all users. */
@Entity
@Table(
        name = "achievements",
        uniqueConstraints = @UniqueConstraint(name = "uk_achievements_code", columnNames = "code")
)
public class Achievement {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @Column(name = "code", nullable = false, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    /** Lowercase icon code consumed by the existing HabitFlow icon set. */
    @Column(name = "icon", nullable = false, length = 40)
    private String icon;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private AchievementCategory category;

    @Column(name = "xp_reward", nullable = false)
    private int xpReward;

    @Enumerated(EnumType.STRING)
    @Column(name = "criteria", nullable = false, length = 40)
    private AchievementCriteria criteria;

    @Column(name = "criteria_target", nullable = false)
    private int criteriaTarget;

    @Column(name = "criteria_description", nullable = false, length = 300)
    private String criteriaDescription;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Achievement() {
        // Required by JPA.
    }

    public Achievement(
            UUID id,
            String code,
            String name,
            String description,
            String icon,
            AchievementCategory category,
            int xpReward,
            AchievementCriteria criteria,
            int criteriaTarget,
            String criteriaDescription,
            int sortOrder
    ) {
        this.id = id;
        updateDefinition(
                code,
                name,
                description,
                icon,
                category,
                xpReward,
                criteria,
                criteriaTarget,
                criteriaDescription,
                sortOrder
        );
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getIcon() {
        return icon;
    }

    public AchievementCategory getCategory() {
        return category;
    }

    public int getXpReward() {
        return xpReward;
    }

    public AchievementCriteria getCriteria() {
        return criteria;
    }

    public int getCriteriaTarget() {
        return criteriaTarget;
    }

    public String getCriteriaDescription() {
        return criteriaDescription;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void updateDefinition(
            String code,
            String name,
            String description,
            String icon,
            AchievementCategory category,
            int xpReward,
            AchievementCriteria criteria,
            int criteriaTarget,
            String criteriaDescription,
            int sortOrder
    ) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.category = category;
        this.xpReward = xpReward;
        this.criteria = criteria;
        this.criteriaTarget = criteriaTarget;
        this.criteriaDescription = criteriaDescription;
        this.sortOrder = sortOrder;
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
}
