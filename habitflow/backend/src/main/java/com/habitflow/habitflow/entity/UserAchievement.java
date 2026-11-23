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

/** A permanent unlock record. Historical unlocks are never removed when activity is undone. */
@Entity
@Table(
        name = "user_achievements",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_user_achievements_user_achievement",
                columnNames = {"user_id", "achievement_id"}
        ),
        indexes = @Index(name = "idx_user_achievements_user_unlocked", columnList = "user_id, unlocked_at")
)
public class UserAchievement {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_user_achievements_user_id")
    )
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "achievement_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_user_achievements_achievement_id")
    )
    private Achievement achievement;

    @Column(name = "unlocked_at", nullable = false)
    private LocalDateTime unlockedAt;

    protected UserAchievement() {
        // Required by JPA.
    }

    public UserAchievement(User user, Achievement achievement, LocalDateTime unlockedAt) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.achievement = achievement;
        this.unlockedAt = unlockedAt == null ? LocalDateTime.now() : unlockedAt;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Achievement getAchievement() {
        return achievement;
    }

    public LocalDateTime getUnlockedAt() {
        return unlockedAt;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (unlockedAt == null) {
            unlockedAt = LocalDateTime.now();
        }
    }
}
