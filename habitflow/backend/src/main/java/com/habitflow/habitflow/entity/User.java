package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** Registered HabitFlow account. Passwords are stored only as BCrypt hashes. */
@Entity
@Table(
        name = "users",
        uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email")
)
public class User {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @ColumnDefault("'UTC'")
    @Column(name = "timezone", nullable = false, length = 100)
    private String timezone = "UTC";

    @Column(name = "avatar_url", length = 512)
    private String avatarUrl;

    @Column(name = "avatar_file_name", length = 120)
    private String avatarFileName;

    @Column(name = "avatar_content_type", length = 100)
    private String avatarContentType;

    /** Incremented on password change so previously issued JWTs stop authenticating. */
    @ColumnDefault("1")
    @Column(name = "token_version", nullable = false)
    private long tokenVersion = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected User() {
        // Required by JPA.
    }

    public User(String fullName, String email, String passwordHash) {
        this.id = UUID.randomUUID();
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.timezone = "UTC";
        this.tokenVersion = 1L;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getTimezone() {
        return timezone;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getAvatarFileName() {
        return avatarFileName;
    }

    public String getAvatarContentType() {
        return avatarContentType;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateProfile(String fullName, String email, String timezone) {
        this.fullName = fullName;
        this.email = email;
        this.timezone = timezone;
    }

    public void setAvatar(String url, String fileName, String contentType) {
        this.avatarUrl = url;
        this.avatarFileName = fileName;
        this.avatarContentType = contentType;
    }

    public void clearAvatar() {
        this.avatarUrl = null;
        this.avatarFileName = null;
        this.avatarContentType = null;
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.tokenVersion++;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "UTC";
        }
        if (tokenVersion <= 0) {
            tokenVersion = 1L;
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
        if (!(other instanceof User user)) {
            return false;
        }
        return id != null && id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
