package com.habitflow.habitflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.DayOfWeek;

/** Tunable intervals and windows for server-side notification delivery. */
@ConfigurationProperties(prefix = "app.notifications")
public class NotificationProperties {

    /** Milliseconds between habit-reminder scans. */
    private long reminderScanMs = 60_000L;
    /** Milliseconds between upcoming-goal-deadline scans. */
    private long goalDeadlineScanMs = 3_600_000L;
    /** Milliseconds between streak-warning scans. */
    private long streakWarningScanMs = 3_600_000L;
    /** Milliseconds between daily-summary scans. */
    private long dailySummaryScanMs = 3_600_000L;
    /** Milliseconds between weekly-summary scans. */
    private long weeklySummaryScanMs = 3_600_000L;
    /** Delay before the first scheduled scan. */
    private long initialDelayMs = 10_000L;
    /** How long a DB-backed scheduler lease remains valid. */
    private long lockLeaseSeconds = 300L;
    /** How late a missed occurrence may still be delivered. */
    private long missedWindowMinutes = 30L;
    /** Days before a goal deadline when a reminder is sent. */
    private int[] goalDeadlineDays = {0, 1, 3, 7};
    /** Local hour after which the daily summary may be delivered. */
    private int dailySummaryHour = 21;
    /** Local day on which the weekly summary may be delivered. */
    private DayOfWeek weeklySummaryDay = DayOfWeek.SUNDAY;
    /** Local hour after which the weekly summary may be delivered. */
    private int weeklySummaryHour = 20;
    /** How many days of delivery/dedupe audit rows to keep (never below one day). */
    private int deliveryRetentionDays = 90;

    public long getReminderScanMs() {
        return reminderScanMs;
    }

    public void setReminderScanMs(long reminderScanMs) {
        this.reminderScanMs = reminderScanMs;
    }

    public long getGoalDeadlineScanMs() {
        return goalDeadlineScanMs;
    }

    public void setGoalDeadlineScanMs(long goalDeadlineScanMs) {
        this.goalDeadlineScanMs = goalDeadlineScanMs;
    }

    public long getStreakWarningScanMs() {
        return streakWarningScanMs;
    }

    public void setStreakWarningScanMs(long streakWarningScanMs) {
        this.streakWarningScanMs = streakWarningScanMs;
    }

    public long getDailySummaryScanMs() {
        return dailySummaryScanMs;
    }

    public void setDailySummaryScanMs(long dailySummaryScanMs) {
        this.dailySummaryScanMs = dailySummaryScanMs;
    }

    public long getWeeklySummaryScanMs() {
        return weeklySummaryScanMs;
    }

    public void setWeeklySummaryScanMs(long weeklySummaryScanMs) {
        this.weeklySummaryScanMs = weeklySummaryScanMs;
    }

    public long getInitialDelayMs() {
        return initialDelayMs;
    }

    public void setInitialDelayMs(long initialDelayMs) {
        this.initialDelayMs = initialDelayMs;
    }

    public long getLockLeaseSeconds() {
        return lockLeaseSeconds;
    }

    public void setLockLeaseSeconds(long lockLeaseSeconds) {
        this.lockLeaseSeconds = lockLeaseSeconds;
    }

    public long getMissedWindowMinutes() {
        return missedWindowMinutes;
    }

    public void setMissedWindowMinutes(long missedWindowMinutes) {
        this.missedWindowMinutes = missedWindowMinutes;
    }

    public int[] getGoalDeadlineDays() {
        return goalDeadlineDays;
    }

    public void setGoalDeadlineDays(int[] goalDeadlineDays) {
        this.goalDeadlineDays = goalDeadlineDays;
    }

    public int getDailySummaryHour() {
        return dailySummaryHour;
    }

    public void setDailySummaryHour(int dailySummaryHour) {
        this.dailySummaryHour = dailySummaryHour;
    }

    public DayOfWeek getWeeklySummaryDay() {
        return weeklySummaryDay;
    }

    public void setWeeklySummaryDay(DayOfWeek weeklySummaryDay) {
        this.weeklySummaryDay = weeklySummaryDay;
    }

    public int getWeeklySummaryHour() {
        return weeklySummaryHour;
    }

    public void setWeeklySummaryHour(int weeklySummaryHour) {
        this.weeklySummaryHour = weeklySummaryHour;
    }

    public int getDeliveryRetentionDays() {
        return deliveryRetentionDays;
    }

    public void setDeliveryRetentionDays(int deliveryRetentionDays) {
        this.deliveryRetentionDays = deliveryRetentionDays;
    }
}
