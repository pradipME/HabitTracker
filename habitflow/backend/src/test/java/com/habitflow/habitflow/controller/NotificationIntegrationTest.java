package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.GoalRequest;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.dto.UpdateSettingsRequest;
import com.habitflow.habitflow.entity.GoalType;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.dto.NotificationResponse;
import com.habitflow.habitflow.entity.Notification;
import com.habitflow.habitflow.entity.NotificationType;
import com.habitflow.habitflow.entity.SchedulerLock;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.gamification.AchievementEngine;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.NotificationDeliveryRepository;
import com.habitflow.habitflow.repository.SchedulerLockRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.service.NotificationDeliveryService;
import com.habitflow.habitflow.service.NotificationSchedulingService;
import com.habitflow.habitflow.service.NotificationService;
import com.habitflow.habitflow.service.SchedulerLockService;
import com.habitflow.habitflow.service.SchedulerLockService.Lease;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end Phase 13 coverage against real persisted notifications, reminders and activity. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(NotificationIntegrationTest.FixedClockConfig.class)
@TestPropertySource(properties = {
        "app.notifications.lock-lease-seconds=0",
        "app.notifications.daily-summary-hour=10",
        "app.notifications.weekly-summary-day=MONDAY",
        "app.notifications.weekly-summary-hour=10"
})
class NotificationIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
    private static final LocalDate START = LocalDate.of(2026, 11, 20);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private HabitRepository habitRepository;
    @Autowired
    private HabitLogRepository habitLogRepository;
    @Autowired
    private SchedulerLockRepository lockRepository;
    @Autowired
    private Clock clock;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private NotificationSchedulingService schedulingService;
    @Autowired
    private SchedulerLockService lockService;
    @Autowired
    private AchievementEngine achievementEngine;
    @Autowired
    private NotificationDeliveryService deliveryService;
    @Autowired
    private NotificationDeliveryRepository deliveryRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void notificationCrudReadStateAndOwnershipAreEnforced() throws Exception {
        TestUser first = registerAndLogin();
        TestUser second = registerAndLogin();
        UUID firstId = userId(first.email());
        UUID secondId = userId(second.email());

        Notification firstOne = notificationService.create(firstId, NotificationType.HABIT_REMINDER,
                "First", "First message", "TEST:FIRST:1", null, null);
        Notification firstTwo = notificationService.create(firstId, NotificationType.GOAL_DEADLINE,
                "Second", "Second message", "TEST:FIRST:2", null, null);
        Notification other = notificationService.create(secondId, NotificationType.STREAK_WARNING,
                "Other", "Other message", "TEST:SECOND:1", null, null);
        assertThat(firstOne).isNotNull();
        assertThat(firstTwo).isNotNull();
        assertThat(other).isNotNull();

        assertThat(getJsonWithToken("/api/v1/notifications", first.token()).size()).isEqualTo(2);
        assertThat(getJsonWithToken("/api/v1/notifications/unread-count", first.token())
                .at("/count").asInt()).isEqualTo(2);

        JsonNode marked = objectMapper.readTree(mockMvc.perform(
                        patch("/api/v1/notifications/" + firstOne.getId() + "/read")
                                .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(marked.at("/read").asBoolean()).isTrue();
        assertThat(getJsonWithToken("/api/v1/notifications/unread-count", first.token())
                .at("/count").asInt()).isEqualTo(1);
        JsonNode list = getJsonWithToken("/api/v1/notifications", first.token());
        boolean foundRead = false;
        for (JsonNode item : list) {
            if (item.at("/id").asText().equals(firstOne.getId().toString())) {
                foundRead = item.at("/read").asBoolean() && !item.at("/readAt").isNull();
            }
        }
        assertThat(foundRead).isTrue();

        String all = mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(all).asInt()).isEqualTo(1);
        assertThat(getJsonWithToken("/api/v1/notifications/unread-count", first.token())
                .at("/count").asInt()).isZero();

        mockMvc.perform(delete("/api/v1/notifications/" + firstTwo.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isNoContent());
        assertThat(getJsonWithToken("/api/v1/notifications", first.token()).size()).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/notifications/" + firstOne.getId() + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(second.token())))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/notifications/" + firstOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(second.token())))
                .andExpect(status().isNotFound());
        assertThat(getJsonWithToken("/api/v1/notifications", second.token()).size()).isEqualTo(1);
    }

    @Test
    void reminderCrudAndOwnershipAreEnforced() throws Exception {
        TestUser first = registerAndLogin();
        TestUser second = registerAndLogin();
        String habit = createDailyHabit(first.token(), "Reminder CRUD habit", START);

        String created = perform("/api/v1/reminders", first.token(), "POST", reminderJson(habit, "10:00",
                List.of("MONDAY"), true, "UTC"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode reminder = objectMapper.readTree(created);
        String id = reminder.at("/id").asText();
        assertThat(reminder.at("/habitId").asText()).isEqualTo(habit);
        assertThat(reminder.at("/reminderTime").asText()).isEqualTo("10:00:00");
        assertThat(reminder.at("/weekdays/0").asText()).isEqualTo("MONDAY");
        assertThat(reminder.at("/timezone").asText()).isEqualTo("UTC");

        assertThat(getJsonWithToken("/api/v1/reminders", first.token()).size()).isEqualTo(1);
        JsonNode updated = objectMapper.readTree(perform("/api/v1/reminders/" + id, first.token(), "PUT",
                        reminderJson(habit, "11:30", List.of("TUESDAY", "FRIDAY"), true, "UTC"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(updated.at("/reminderTime").asText()).isEqualTo("11:30:00");
        assertThat(updated.at("/weekdays").size()).isEqualTo(2);

        JsonNode toggled = objectMapper.readTree(mockMvc.perform(patch("/api/v1/reminders/" + id
                                + "/toggle").param("enabled", "false")
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(toggled.at("/enabled").asBoolean()).isFalse();

        mockMvc.perform(put("/api/v1/reminders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(second.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reminderJson(habit, "10:00", List.of("MONDAY"), true, "UTC")))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/reminders/" + id + "/toggle").param("enabled", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(second.token())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/reminders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isNoContent());
        assertThat(getJsonWithToken("/api/v1/reminders", first.token()).isEmpty()).isTrue();
    }

    @Test
    void remindersRespectWeekdaysTimezoneCompletionArchiveAndDuplicateDelivery() throws Exception {
        TestUser utcUser = registerAndLogin();
        String habit = createDailyHabit(utcUser.token(), "Due UTC habit", START);
        createReminder(utcUser.token(), habit, "10:00", List.of("MONDAY"), "UTC");
        schedulingService.processDueReminders();
        schedulingService.processDueReminders();
        assertThat(countNotifications(userId(utcUser.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);

        String completedHabit = createDailyHabit(utcUser.token(), "Already done habit", START);
        createReminder(utcUser.token(), completedHabit, "10:00", List.of("MONDAY"), "UTC");
        complete(utcUser.token(), completedHabit, TODAY).andExpect(status().isCreated());
        schedulingService.processDueReminders();
        assertThat(countNotifications(userId(utcUser.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);

        String archivedHabit = createDailyHabit(utcUser.token(), "Archived habit", START);
        createReminder(utcUser.token(), archivedHabit, "10:00", List.of("MONDAY"), "UTC");
        mockMvc.perform(patch("/api/v1/habits/" + archivedHabit + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(utcUser.token())))
                .andExpect(status().isOk());
        schedulingService.processDueReminders();
        assertThat(countNotifications(userId(utcUser.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);

        String deletedHabit = createDailyHabit(utcUser.token(), "Deleted habit", START);
        createReminder(utcUser.token(), deletedHabit, "10:00", List.of("MONDAY"), "UTC");
        mockMvc.perform(delete("/api/v1/habits/" + deletedHabit)
                        .header(HttpHeaders.AUTHORIZATION, bearer(utcUser.token())))
                .andExpect(status().isNoContent());
        schedulingService.processDueReminders();
        assertThat(countNotifications(userId(utcUser.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);

        TestUser zoneUser = registerAndLogin();
        updateTimezone(zoneUser.token(), "Pacific/Kiritimati");
        String zoneHabit = createDailyHabit(zoneUser.token(), "Pacific habit", START);
        // At the fixed instant this zone is already Tuesday 00:00.
        createReminder(zoneUser.token(), zoneHabit, "00:00", List.of("TUESDAY"), "Pacific/Kiritimati");
        createReminder(zoneUser.token(), zoneHabit, "00:00", List.of("MONDAY"), "Pacific/Kiritimati");
        schedulingService.processDueReminders();
        assertThat(countNotifications(userId(zoneUser.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);
    }

    @Test
    void missedRemindersAreDeliveredOnlyInsideConfiguredWindow() throws Exception {
        TestUser user = registerAndLogin();
        String habit = createDailyHabit(user.token(), "Missed window habit", START);
        // Fixed clock is Monday 10:00 UTC; 09:45 is 15 minutes late, 09:00 is 60 minutes late.
        createReminder(user.token(), habit, "09:45", List.of("MONDAY"), "UTC");
        createReminder(user.token(), habit, "09:00", List.of("MONDAY"), "UTC");

        schedulingService.processDueReminders();
        schedulingService.processDueReminders();

        assertThat(countNotifications(userId(user.email()), NotificationType.HABIT_REMINDER)).isEqualTo(1);
    }

    @Test
    void disabledPreferencesSuppressAutomaticNotificationsWithoutBlockingUnlock() throws Exception {
        TestUser muted = registerAndLogin();
        updateSettings(muted.token(), false, true, false);
        String mutedHabit = createDailyHabit(muted.token(), "Muted habit", START);
        complete(muted.token(), mutedHabit, TODAY).andExpect(status().isCreated());
        assertThat(countNotifications(userId(muted.email()), NotificationType.ACHIEVEMENT_UNLOCKED)).isZero();

        TestUser active = registerAndLogin();
        String habit = createDailyHabit(active.token(), "Unlocking habit", START);
        complete(active.token(), habit, TODAY).andExpect(status().isCreated());
        UUID activeId = userId(active.email());
        assertThat(countNotifications(activeId, NotificationType.ACHIEVEMENT_UNLOCKED)).isEqualTo(1);
        achievementEngine.evaluateAll(activeId);
        assertThat(countNotifications(activeId, NotificationType.ACHIEVEMENT_UNLOCKED)).isEqualTo(1);

        createGoal(active.token(), "Real goal", GoalType.DAILY, 1, START, TODAY.plusDays(7),
                List.of(UUID.fromString(habit)));
        assertThat(countNotifications(activeId, NotificationType.GOAL_COMPLETED)).isEqualTo(1);
        getJsonWithToken("/api/v1/goals", active.token());
        assertThat(countNotifications(activeId, NotificationType.GOAL_COMPLETED)).isEqualTo(1);
    }

    @Test
    void scheduledDeadlineStreakAndSummaryJobsAreIdempotentAndPreferenceAware() throws Exception {
        TestUser user = registerAndLogin();
        UUID userId = userId(user.email());
        String habit = createDailyHabit(user.token(), "Streak habit", START);
        seedLog(user.email(), habit, TODAY.minusDays(1));
        createGoal(user.token(), "Deadline goal", GoalType.DAILY, 100, START, TODAY,
                List.of(UUID.fromString(habit)));

        schedulingService.processGoalDeadlines();
        schedulingService.processGoalDeadlines();
        assertThat(countNotifications(userId, NotificationType.GOAL_DEADLINE)).isEqualTo(1);

        schedulingService.processStreakWarnings();
        schedulingService.processStreakWarnings();
        assertThat(countNotifications(userId, NotificationType.STREAK_WARNING)).isEqualTo(1);

        schedulingService.processDailySummaries();
        schedulingService.processDailySummaries();
        assertThat(countNotifications(userId, NotificationType.DAILY_SUMMARY)).isEqualTo(1);

        schedulingService.processWeeklySummaries();
        assertThat(countNotifications(userId, NotificationType.WEEKLY_SUMMARY)).isZero();
        updateSettings(user.token(), true, true, true);
        schedulingService.processWeeklySummaries();
        schedulingService.processWeeklySummaries();
        assertThat(countNotifications(userId, NotificationType.WEEKLY_SUMMARY)).isEqualTo(1);

        updateSettings(user.token(), false, true, true);
        schedulingService.processGoalDeadlines();
        schedulingService.processStreakWarnings();
        schedulingService.processDailySummaries();
        schedulingService.processWeeklySummaries();
        assertThat(countNotifications(userId, NotificationType.GOAL_DEADLINE)).isEqualTo(1);
        assertThat(countNotifications(userId, NotificationType.STREAK_WARNING)).isEqualTo(1);
        assertThat(countNotifications(userId, NotificationType.DAILY_SUMMARY)).isEqualTo(1);
        assertThat(countNotifications(userId, NotificationType.WEEKLY_SUMMARY)).isEqualTo(1);
    }

    @Test
    void streakWarningAndDailySummaryUseTheScheduledActiveHabitSet() throws Exception {
        TestUser user = registerAndLogin();
        UUID userId = userId(user.email());
        String atRisk = createDailyHabit(user.token(), "At risk habit", START);
        String completed = createDailyHabit(user.token(), "Completed habit", START);
        String archived = createDailyHabit(user.token(), "Archived but logged habit", START);

        seedLog(user.email(), atRisk, TODAY.minusDays(1));
        complete(user.token(), completed, TODAY).andExpect(status().isCreated());
        complete(user.token(), archived, TODAY).andExpect(status().isCreated());
        mockMvc.perform(patch("/api/v1/habits/" + archived + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user.token())))
                .andExpect(status().isOk());

        schedulingService.processStreakWarnings();
        List<NotificationResponse> warnings = notificationService.list(userId, 200).stream()
                .filter(notification -> notification.type() == NotificationType.STREAK_WARNING)
                .toList();
        // The other habit was completed today, but the at-risk habit still has no log today.
        assertThat(warnings).hasSize(1);

        schedulingService.processDailySummaries();
        List<NotificationResponse> summaries = notificationService.list(userId, 200).stream()
                .filter(notification -> notification.type() == NotificationType.DAILY_SUMMARY)
                .toList();
        assertThat(summaries).hasSize(1);
        // The archived habit's log must not count toward today's scheduled completions.
        assertThat(summaries.get(0).message())
                .isEqualTo("You completed 1 of 2 scheduled habits today.");
    }

    @Test
    void deliveryRetentionOnlyDeletesKeysOlderThanTheConfiguredWindow() throws Exception {
        TestUser user = registerAndLogin();
        UUID userId = userId(user.email());
        String oldKey = "RETENTION:OLD:" + UUID.randomUUID();
        String newKey = "RETENTION:NEW:" + UUID.randomUUID();
        assertThat(notificationService.create(userId, NotificationType.HABIT_REMINDER,
                "Old", "Old delivery", oldKey, null, null)).isNotNull();
        assertThat(notificationService.create(userId, NotificationType.HABIT_REMINDER,
                "New", "New delivery", newKey, null, null)).isNotNull();

        jdbcTemplate.update(
                "update notification_deliveries set created_at = ? where dedupe_key = ?",
                LocalDateTime.now(clock).minusDays(120), oldKey
        );

        assertThat(deliveryService.deleteExpiredDeliveries()).isEqualTo(1);
        assertThat(deliveryRepository.existsByDedupeKey(oldKey)).isFalse();
        assertThat(deliveryRepository.existsByDedupeKey(newKey)).isTrue();
    }

    @Test
    void databaseLeasePreventsTwoApplicationInstancesFromClaimingSameJob() {
        String name = "test-lock-" + UUID.randomUUID();
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isTrue();
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isFalse();

        SchedulerLock lock = lockRepository.findById(name).orElseThrow();
        lock.acquire(LocalDateTime.now(clock).minusSeconds(1), "expired");
        lockRepository.saveAndFlush(lock);
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isTrue();
    }

    @Test
    void leaseReleaseAndRenewAreOwnerChecked() {
        String name = "owned-lock-" + UUID.randomUUID();
        Lease lease = lockService.acquire(name, Duration.ofSeconds(60));
        assertThat(lease).isNotNull();
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isFalse();

        Lease foreign = new Lease(name, "not-the-owner");
        assertThat(lockService.renew(foreign, Duration.ofSeconds(60))).isFalse();
        lockService.release(foreign);
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isFalse();

        assertThat(lockService.renew(lease, Duration.ofSeconds(120))).isTrue();
        lockService.release(lease);
        assertThat(lockService.tryAcquire(name, Duration.ofSeconds(60))).isTrue();
    }

    @Test
    void allNotificationAndReminderEndpointsRequireJwt() throws Exception {
        for (String endpoint : List.of(
                "/api/v1/notifications",
                "/api/v1/notifications/unread-count",
                "/api/v1/reminders"
        )) {
            mockMvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(patch("/api/v1/notifications/read-all")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/reminders")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    private long countNotifications(UUID userId, NotificationType type) {
        return notificationService.list(userId, 200).stream()
                .filter(notification -> notification.type() == type)
                .count();
    }

    private JsonNode getJsonWithToken(String path, String token) throws Exception {
        MvcResult result = mockMvc.perform(get(path)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private org.springframework.test.web.servlet.ResultActions perform(
            String path, String token, String method, String body
    ) throws Exception {
        var request = switch (method) {
            case "POST" -> post(path);
            case "PUT" -> put(path);
            default -> throw new IllegalArgumentException(method);
        };
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String reminderJson(
            String habitId, String time, List<String> weekdays, boolean enabled, String timezone
    ) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("habitId", habitId);
        body.put("reminderTime", time);
        body.put("weekdays", weekdays);
        body.put("enabled", enabled);
        body.put("timezone", timezone);
        return objectMapper.writeValueAsString(body);
    }

    private void createReminder(
            String token, String habitId, String time, List<String> weekdays, String timezone
    ) throws Exception {
        perform("/api/v1/reminders", token, "POST", reminderJson(habitId, time, weekdays, true, timezone))
                .andExpect(status().isCreated());
    }

    private String createDailyHabit(String token, String name, LocalDate startDate) throws Exception {
        HabitRequest request = new HabitRequest(name, "Notification test", HabitCategory.HEALTH.name(),
                "target", "#6C5CE7", HabitFrequency.DAILY, Set.of(), startDate, null);
        MvcResult result = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/id").asText();
    }

    private void createGoal(
            String token, String title, GoalType type, int target, LocalDate start,
            LocalDate deadline, List<UUID> habitIds
    ) throws Exception {
        GoalRequest request = new GoalRequest(title, "Notification test", type, target,
                start, deadline, habitIds);
        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions complete(
            String token, String habitId, LocalDate date
    ) throws Exception {
        var request = post("/api/v1/habits/" + habitId + "/complete")
                .header(HttpHeaders.AUTHORIZATION, bearer(token));
        if (date != null) {
            request.param("date", date.toString());
        }
        return mockMvc.perform(request);
    }

    private void seedLog(String email, String habitId, LocalDate date) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        Habit habit = habitRepository.findByIdAndUserId(UUID.fromString(habitId), user.getId()).orElseThrow();
        habitLogRepository.save(new HabitLog(habit, user, date, date.atTime(9, 0),
                LocalDateTime.of(2026, 11, 23, 10, 0)));
    }

    private void updateTimezone(String token, String timezone) throws Exception {
        JsonNode profile = getJsonWithToken("/api/v1/users/me", token);
        Map<String, String> body = new LinkedHashMap<>();
        body.put("fullName", profile.at("/fullName").asText());
        body.put("email", profile.at("/email").asText());
        body.put("timezone", timezone);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private void updateSettings(
            String token, boolean notificationsEnabled, boolean dailyReminder, boolean weeklySummary
    ) throws Exception {
        UpdateSettingsRequest request = new UpdateSettingsRequest("dark", "UTC", notificationsEnabled,
                false, dailyReminder, weeklySummary);
        mockMvc.perform(put("/api/v1/users/me/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    private UUID userId(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private TestUser registerAndLogin() throws Exception {
        String email = "notification-user-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Alex Morgan\",\"email\":\"" + email
                                + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return new TestUser(email, objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/accessToken").asText());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestUser(String email, String token) {
    }
}
