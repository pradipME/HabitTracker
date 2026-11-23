package com.habitflow.habitflow.scheduling;

import com.habitflow.habitflow.service.NotificationDeliveryService;
import com.habitflow.habitflow.service.NotificationSchedulingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Real Spring scheduled jobs. Intervals come from application configuration; the scheduler can be
 * disabled in tests, while the delivery service remains directly invokable.
 */
@Component
@ConditionalOnProperty(
        prefix = "app.notifications",
        name = "scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class NotificationScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationSchedulingService service;
    private final NotificationDeliveryService deliveryService;

    public NotificationScheduler(
            NotificationSchedulingService service,
            NotificationDeliveryService deliveryService
    ) {
        this.service = service;
        this.deliveryService = deliveryService;
    }

    @Scheduled(
            fixedDelayString = "${app.notifications.reminder-scan-ms:60000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void deliverHabitReminders() {
        service.processDueReminders();
    }

    @Scheduled(
            fixedDelayString = "${app.notifications.goal-deadline-scan-ms:3600000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void deliverGoalDeadlineReminders() {
        service.processGoalDeadlines();
    }

    @Scheduled(
            fixedDelayString = "${app.notifications.streak-warning-scan-ms:3600000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void deliverStreakWarnings() {
        service.processStreakWarnings();
    }

    @Scheduled(
            fixedDelayString = "${app.notifications.daily-summary-scan-ms:3600000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void deliverDailySummaries() {
        service.processDailySummaries();
    }

    @Scheduled(
            fixedDelayString = "${app.notifications.weekly-summary-scan-ms:3600000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void deliverWeeklySummaries() {
        service.processWeeklySummaries();
    }

    /** Daily retention sweep for delivery audit rows; failures must not stop other jobs. */
    @Scheduled(
            fixedDelayString = "${app.notifications.delivery-cleanup-scan-ms:86400000}",
            initialDelayString = "${app.notifications.initial-delay-ms:10000}"
    )
    public void cleanupDeliveryRetention() {
        try {
            deliveryService.deleteExpiredDeliveries();
        } catch (RuntimeException exception) {
            LOG.warn("Failed delivery retention cleanup", exception);
        }
    }
}
