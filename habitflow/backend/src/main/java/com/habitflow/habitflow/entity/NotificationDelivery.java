package com.habitflow.habitflow.entity;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Immutable audit record for one attempted delivery. The unique dedupe key is the final guard
 * against duplicate notifications when several application instances run the same scheduler.
 */
@Entity
@Table(
        name = "notification_deliveries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_notification_deliveries_dedupe",
                columnNames = "dedupe_key"
        ),
        indexes = @Index(name = "idx_notification_deliveries_user", columnList = "user_id")
)
public class NotificationDelivery {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_notification_deliveries_user_id")
    )
    private User user;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "notification_id", nullable = false, updatable = false, length = 36)
    private UUID notificationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 40)
    private NotificationType type;

    @Column(name = "related_id", length = 100)
    private String relatedId;

    @Column(name = "dedupe_key", nullable = false, updatable = false, length = 255)
    private String dedupeKey;

    /** Local date-time of the scheduled occurrence in the user's/reminder's timezone. */
    @Column(name = "scheduled_for")
    private LocalDateTime scheduledFor;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected NotificationDelivery() {
        // Required by JPA.
    }

    public NotificationDelivery(
            User user,
            UUID notificationId,
            NotificationType type,
            String relatedId,
            String dedupeKey,
            LocalDateTime scheduledFor,
            LocalDateTime createdAt
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.notificationId = notificationId;
        this.type = type;
        this.relatedId = relatedId;
        this.dedupeKey = dedupeKey;
        this.scheduledFor = scheduledFor;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getNotificationId() {
        return notificationId;
    }

    public String getDedupeKey() {
        return dedupeKey;
    }
}
