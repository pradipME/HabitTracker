package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** Per-user persistent preferences. The primary key is the owning user's id. */
@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private UUID userId;

    @ColumnDefault("'dark'")
    @Column(name = "theme", nullable = false, length = 10)
    private String theme = "dark";

    @ColumnDefault("'UTC'")
    @Column(name = "timezone", nullable = false, length = 100)
    private String timezone = "UTC";

    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled = true;

    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    @Column(name = "daily_reminder", nullable = false)
    private boolean dailyReminder = true;

    @Column(name = "weekly_summary", nullable = false)
    private boolean weeklySummary = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected UserSettings() {
        // Required by JPA.
    }

    public UserSettings(UUID userId) {
        this(userId, "UTC");
    }

    public UserSettings(UUID userId, String timezone) {
        this.userId = userId;
        this.timezone = timezone;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTheme() {
        return theme;
    }

    public String getTimezone() {
        return timezone;
    }

    public boolean isNotificationsEnabled() {
        return notificationsEnabled;
    }

    public boolean isEmailNotifications() {
        return emailNotifications;
    }

    public boolean isDailyReminder() {
        return dailyReminder;
    }

    public boolean isWeeklySummary() {
        return weeklySummary;
    }

    public void update(
            String theme,
            String timezone,
            boolean notificationsEnabled,
            boolean emailNotifications,
            boolean dailyReminder,
            boolean weeklySummary
    ) {
        this.theme = theme;
        this.timezone = timezone;
        this.notificationsEnabled = notificationsEnabled;
        this.emailNotifications = emailNotifications;
        this.dailyReminder = dailyReminder;
        this.weeklySummary = weeklySummary;
    }

    @PrePersist
    void onCreate() {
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
