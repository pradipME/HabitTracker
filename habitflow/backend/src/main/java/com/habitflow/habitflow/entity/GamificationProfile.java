package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** One persistent gamification profile per registered user. XP is only ever added on unlock. */
@Entity
@Table(
        name = "gamification_profiles",
        indexes = @Index(name = "idx_gamification_profiles_xp_achievements", columnList = "total_xp, unlocked_achievements")
)
public class GamificationProfile {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            unique = true,
            foreignKey = @ForeignKey(name = "fk_gamification_profiles_user_id")
    )
    private User user;

    @Column(name = "total_xp", nullable = false)
    private int totalXp;

    @Column(name = "level", nullable = false)
    private int level;

    @Column(name = "unlocked_achievements", nullable = false)
    private int unlockedAchievements;

    @Column(name = "last_evaluated_at")
    private LocalDateTime lastEvaluatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected GamificationProfile() {
        // Required by JPA.
    }

    public GamificationProfile(User user) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.totalXp = 0;
        this.level = 1;
        this.unlockedAchievements = 0;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public int getTotalXp() {
        return totalXp;
    }

    public int getLevel() {
        return level;
    }

    public int getUnlockedAchievements() {
        return unlockedAchievements;
    }

    public LocalDateTime getLastEvaluatedAt() {
        return lastEvaluatedAt;
    }

    public void addXp(int amount) {
        if (amount > 0) {
            this.totalXp += amount;
        }
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public void setUnlockedAchievements(int unlockedAchievements) {
        this.unlockedAchievements = unlockedAchievements;
    }

    public void markEvaluated(LocalDateTime timestamp) {
        this.lastEvaluatedAt = timestamp;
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
