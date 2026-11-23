package com.habitflow.habitflow.service;

import com.habitflow.habitflow.config.NotificationProperties;
import com.habitflow.habitflow.entity.NotificationDelivery;
import com.habitflow.habitflow.entity.NotificationType;
import com.habitflow.habitflow.repository.NotificationDeliveryRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Reserves a delivery key in its own transaction. The unique database key is the cross-instance
 * guard: only the instance that reserves a key may create the matching notification.
 */
@Service
public class NotificationDeliveryService {

    private final NotificationDeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final NotificationProperties properties;
    private final Clock clock;
    private final TransactionTemplate requiresNewTemplate;

    public NotificationDeliveryService(
            NotificationDeliveryRepository deliveryRepository,
            UserRepository userRepository,
            NotificationProperties properties,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.deliveryRepository = deliveryRepository;
        this.userRepository = userRepository;
        this.properties = properties;
        this.clock = clock;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * The insert runs in its own transaction and the unique-key failure is caught outside it, so a
     * losing racer does not mark the caller's transaction rollback-only.
     */
    public boolean reserve(
            UUID userId,
            UUID notificationId,
            NotificationType type,
            String relatedId,
            String dedupeKey,
            LocalDateTime scheduledFor,
            LocalDateTime createdAt
    ) {
        if (dedupeKey == null || dedupeKey.isBlank()
                || deliveryRepository.existsByDedupeKey(dedupeKey)) {
            return false;
        }
        if (!userRepository.existsById(userId)) {
            return false;
        }
        try {
            requiresNewTemplate.executeWithoutResult(status -> deliveryRepository.saveAndFlush(
                    new NotificationDelivery(
                            userRepository.getReferenceById(userId),
                            notificationId,
                            type,
                            relatedId,
                            dedupeKey,
                            scheduledFor,
                            createdAt
                    )
            ));
            return true;
        } catch (DataIntegrityViolationException exception) {
            // Another instance reserved the same key first.
            return false;
        }
    }

    /**
     * Removes old delivery audit rows. The retention window is always at least one day so keys
     * protecting same-day repeat notifications stay active.
     */
    @Transactional
    public int deleteExpiredDeliveries() {
        int retentionDays = Math.max(1, properties.getDeliveryRetentionDays());
        LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(retentionDays);
        return deliveryRepository.deleteByCreatedAtBefore(cutoff);
    }
}
