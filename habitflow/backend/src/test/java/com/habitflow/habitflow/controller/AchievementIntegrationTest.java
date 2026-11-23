package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.GoalRequest;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.GoalType;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitLog;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end Phase 12 coverage against real HabitLog and Goal records. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AchievementIntegrationTest.FixedClockConfig.class)
class AchievementIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
    private static final LocalDate START = LocalDate.of(2026, 11, 20);
    private static final LocalDateTime AUDIT_TIME = LocalDateTime.of(2026, 11, 23, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private HabitRepository habitRepository;

    @Autowired
    private HabitLogRepository habitLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void catalogIsSeededAndFirstCompletionAwardsXpExactlyOnce() throws Exception {
        TestUser user = registerAndLogin();

        mockMvc.perform(get("/api/v1/achievements")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].code").value("FIRST_HABIT_COMPLETED"))
                .andExpect(jsonPath("$[0].name").value("First Habit Completed"))
                .andExpect(jsonPath("$[0].xpReward").value(50))
                .andExpect(jsonPath("$[0].criteriaTarget").value(1))
                .andExpect(jsonPath("$[0].unlocked").value(false))
                .andExpect(jsonPath("$[9].code").value("CONSISTENCY_30_DAYS"));

        JsonNode freshProgress = getJson("/api/v1/achievements/progress", user.token());
        assertThat(freshProgress.at("/totalAchievements").asInt()).isEqualTo(10);
        assertThat(freshProgress.at("/unlockedAchievements").asInt()).isZero();
        assertThat(freshProgress.at("/totalXp").asInt()).isZero();
        assertThat(freshProgress.at("/level").asInt()).isEqualTo(1);

        String firstHabit = createDailyHabit(user.token(), "First habit", START);
        String secondHabit = createDailyHabit(user.token(), "Second habit", START);

        complete(user.token(), firstHabit, TODAY).andExpect(status().isCreated());

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(50);
        assertThat(profile.at("/level").asInt()).isEqualTo(1);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(1);
        assertThat(profile.at("/totalAchievements").asInt()).isEqualTo(10);
        assertThat(profile.at("/recentUnlocks").size()).isEqualTo(1);
        assertThat(profile.at("/recentUnlocks/0/code").asText()).isEqualTo("FIRST_HABIT_COMPLETED");
        assertThat(profile.at("/recentUnlocks/0/unlockedAt").asText()).isNotBlank();

        // A second completion on a non-consecutive date cannot re-award the first milestone.
        complete(user.token(), secondHabit, START).andExpect(status().isCreated());
        complete(user.token(), firstHabit, TODAY).andExpect(status().isConflict());

        profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(50);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(1);
        assertThat(getJson("/api/v1/achievements/unlocked", user.token()).size()).isEqualTo(1);
    }

    @Test
    void streakMilestonesAreBackfilledFromHistoricalRealCompletions() throws Exception {
        TestUser user = registerAndLogin();
        String streakHabit = createDailyHabit(user.token(), "Streak habit", TODAY.minusDays(29));
        // A second, untouched habit keeps rolling consistency below the 80% threshold.
        createDailyHabit(user.token(), "Comparison habit", TODAY.minusDays(29));

        seedLogs(user.email(), streakHabit, TODAY.minusDays(29), 30, 1);

        JsonNode progress = getJson("/api/v1/achievements/progress", user.token());
        assertThat(progress.at("/totalXp").asInt()).isEqualTo(850);
        assertThat(progress.at("/level").asInt()).isEqualTo(5);
        assertThat(progress.at("/unlockedAchievements").asInt()).isEqualTo(4);
        assertUnlocked(progress, "FIRST_HABIT_COMPLETED", true);
        assertUnlocked(progress, "STREAK_3_DAYS", true);
        assertUnlocked(progress, "STREAK_7_DAYS", true);
        assertUnlocked(progress, "STREAK_30_DAYS", true);
        assertUnlocked(progress, "COMPLETIONS_100", false);

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(850);
        assertThat(profile.at("/currentLevelXp").asInt()).isEqualTo(50);
        assertThat(profile.at("/nextLevelXp").asInt()).isEqualTo(1200);
        assertThat(profile.at("/xpToNextLevel").asInt()).isEqualTo(350);
    }

    @Test
    void completionMilestonesAndLevelProgressionUseCumulativeXp() throws Exception {
        TestUser user = registerAndLogin();
        LocalDate firstDate = TODAY.minusDays(1999);
        String habit = createDailyHabit(user.token(), "Every other day", firstDate);

        // Every other day avoids streak awards, leaving only the four completion milestones.
        seedLogs(user.email(), habit, firstDate, 1000, 2);

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(2550);
        assertThat(profile.at("/level").asInt()).isEqualTo(8);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(4);
        assertThat(profile.at("/currentLevelXp").asInt()).isEqualTo(310);
        assertThat(profile.at("/nextLevelXp").asInt()).isEqualTo(2880);
        assertThat(profile.at("/xpToNextLevel").asInt()).isEqualTo(330);
        assertThat(profile.at("/progressToNextLevelPercentage").asDouble())
                .isCloseTo(48.4375, offset(0.01));

        JsonNode progress = getJson("/api/v1/achievements/progress", user.token());
        assertUnlocked(progress, "COMPLETIONS_100", true);
        assertUnlocked(progress, "COMPLETIONS_500", true);
        assertUnlocked(progress, "COMPLETIONS_1000", true);
        assertUnlocked(progress, "STREAK_3_DAYS", false);
        assertUnlocked(progress, "CONSISTENCY_30_DAYS", false);
    }

    @Test
    void dailyBurstAndRollingConsistencyMilestonesUnlockTogether() throws Exception {
        TestUser user = registerAndLogin();
        List<String> habits = new ArrayList<>();
        for (int index = 1; index <= 10; index++) {
            habits.add(createDailyHabit(user.token(), "Daily habit " + index, TODAY.minusDays(29)));
        }
        for (String habit : habits) {
            seedLogs(user.email(), habit, TODAY.minusDays(29), 30, 1);
        }

        JsonNode progress = getJson("/api/v1/achievements/progress", user.token());
        assertThat(progress.at("/totalXp").asInt()).isEqualTo(2000);
        assertThat(progress.at("/level").asInt()).isEqualTo(7);
        assertUnlocked(progress, "TEN_HABITS_ONE_DAY", true);
        assertUnlocked(progress, "CONSISTENCY_30_DAYS", true);
        assertUnlocked(progress, "STREAK_30_DAYS", true);
        assertUnlocked(progress, "COMPLETIONS_100", true);
        assertUnlocked(progress, "COMPLETIONS_500", false);
    }

    @Test
    void goalCompletionAwardsGoalAchievementFromRealGoalProgress() throws Exception {
        TestUser user = registerAndLogin();
        String habit = createDailyHabit(user.token(), "Goal habit", START);
        complete(user.token(), habit, TODAY).andExpect(status().isCreated());

        createGoal(user.token(), "First real goal", GoalType.DAILY, 1, START,
                TODAY.plusDays(7), List.of(UUID.fromString(habit)));

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(200);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(2);
        assertThat(hasUnlock(profile, "FIRST_GOAL_COMPLETED")).isTrue();

        // Re-reading the completed goal must not award the unlock again.
        mockMvc.perform(get("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user.token())))
                .andExpect(status().isOk());
        profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(200);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(2);
    }

    @Test
    void undoRecalculatesLiveProgressWithoutRemovingHistoricalUnlocks() throws Exception {
        TestUser user = registerAndLogin();
        String habit = createDailyHabit(user.token(), "Undo streak", TODAY.minusDays(2));
        // Keeps the rolling 30-day completion rate below the consistency achievement target.
        createDailyHabit(user.token(), "Comparison habit", TODAY.minusDays(29));
        complete(user.token(), habit, TODAY.minusDays(2)).andExpect(status().isCreated());
        complete(user.token(), habit, TODAY.minusDays(1)).andExpect(status().isCreated());
        complete(user.token(), habit, TODAY).andExpect(status().isCreated());

        JsonNode beforeUndo = getJson("/api/v1/gamification/profile", user.token());
        assertThat(beforeUndo.at("/totalXp").asInt()).isEqualTo(150);
        assertThat(beforeUndo.at("/unlockedAchievements").asInt()).isEqualTo(2);

        undo(user.token(), habit, TODAY.minusDays(1)).andExpect(status().isOk());

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(150);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(2);

        JsonNode progress = getJson("/api/v1/achievements/progress", user.token());
        JsonNode streakCard = achievement(progress, "STREAK_3_DAYS");
        assertThat(streakCard.at("/unlocked").asBoolean()).isTrue();
        assertThat(streakCard.at("/currentProgress").asInt()).isEqualTo(3);
        assertThat(streakCard.at("/progressPercentage").asDouble()).isEqualTo(100.0);
        assertThat(streakCard.at("/remaining").asInt()).isZero();
        assertThat(getJson("/api/v1/achievements/unlocked", user.token()).size()).isEqualTo(2);
    }

    @Test
    void futureDatesAreRejectedUsingTheUsersTimezone() throws Exception {
        TestUser user = registerAndLogin();
        updateTimezone(user.token(), "Pacific/Kiritimati");
        String habit = createDailyHabit(user.token(), "Timezone habit", START);

        // At the fixed instant this zone is already 2026-11-24.
        complete(user.token(), habit, null).andExpect(status().isCreated());
        complete(user.token(), habit, LocalDate.of(2026, 11, 25))
                .andExpect(status().isBadRequest());

        JsonNode profile = getJson("/api/v1/gamification/profile", user.token());
        assertThat(profile.at("/timezone").asText()).isEqualTo("Pacific/Kiritimati");
        assertThat(profile.at("/totalXp").asInt()).isEqualTo(50);
        assertThat(profile.at("/unlockedAchievements").asInt()).isEqualTo(1);
        assertThat(getJson("/api/v1/achievements/progress", user.token())
                .at("/timezone").asText()).isEqualTo("Pacific/Kiritimati");
    }

    @Test
    void usersAreIsolatedAndLeaderboardExposesOnlySafeProfileFields() throws Exception {
        TestUser first = registerAndLogin();
        TestUser second = registerAndLogin();
        String firstHabit = createDailyHabit(first.token(), "First user habit", START);
        complete(first.token(), firstHabit, TODAY).andExpect(status().isCreated());

        JsonNode firstProfile = getJson("/api/v1/gamification/profile", first.token());
        JsonNode secondProfile = getJson("/api/v1/gamification/profile", second.token());
        assertThat(firstProfile.at("/totalXp").asInt()).isEqualTo(50);
        assertThat(secondProfile.at("/totalXp").asInt()).isZero();
        assertThat(getJson("/api/v1/achievements/unlocked", second.token()).size()).isZero();
        String firstUnlockId = firstProfile.at("/recentUnlocks/0/id").asText();

        String secondHabit = createDailyHabit(second.token(), "Second user habit", START);
        complete(second.token(), secondHabit, TODAY).andExpect(status().isCreated());
        JsonNode secondUnlocks = getJson("/api/v1/achievements/unlocked", second.token());
        assertThat(secondUnlocks.size()).isEqualTo(1);
        assertThat(secondUnlocks.get(0).at("/id").asText()).isNotEqualTo(firstUnlockId);

        String leaderboard = mockMvc.perform(get("/api/v1/gamification/leaderboard")
                        .param("limit", "100")
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalParticipants").isNumber())
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[0].displayName").exists())
                .andExpect(jsonPath("$.entries[0].level").isNumber())
                .andExpect(jsonPath("$.entries[0].totalXp").isNumber())
                .andExpect(jsonPath("$.entries[0].unlockedAchievements").isNumber())
                .andExpect(jsonPath("$.entries[0].email").doesNotExist())
                .andExpect(jsonPath("$.entries[0].fullName").doesNotExist())
                .andExpect(jsonPath("$.entries[0].timezone").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(leaderboard).doesNotContain("@example.com")
                .doesNotContain("Alex Morgan")
                .doesNotContain("Pacific/")
                .doesNotContain("\"UTC\"");

        mockMvc.perform(get("/api/v1/gamification/leaderboard")
                        .param("limit", "0")
                        .header(HttpHeaders.AUTHORIZATION, bearer(first.token())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void achievementAndGamificationEndpointsRequireJwt() throws Exception {
        List<String> endpoints = List.of(
                "/api/v1/achievements",
                "/api/v1/achievements/unlocked",
                "/api/v1/achievements/progress",
                "/api/v1/gamification/profile",
                "/api/v1/gamification/leaderboard"
        );
        for (String endpoint : endpoints) {
            mockMvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        }
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    private void assertUnlocked(JsonNode progress, String code, boolean expected) {
        assertThat(achievement(progress, code).at("/unlocked").asBoolean()).isEqualTo(expected);
    }

    private JsonNode achievement(JsonNode progress, String code) {
        for (JsonNode entry : progress.at("/achievements")) {
            if (code.equals(entry.at("/code").asText())) {
                return entry;
            }
        }
        throw new AssertionError("Achievement not found in response: " + code);
    }

    private boolean hasUnlock(JsonNode profile, String code) {
        for (JsonNode unlock : profile.at("/recentUnlocks")) {
            if (code.equals(unlock.at("/code").asText())) {
                return true;
            }
        }
        return false;
    }

    private JsonNode getJson(String path, String token) throws Exception {
        MvcResult result = mockMvc.perform(get(path)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void seedLogs(String email, String habitId, LocalDate firstDate, int count, int stepDays) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        Habit habit = habitRepository.findByIdAndUserId(UUID.fromString(habitId), user.getId()).orElseThrow();
        List<HabitLog> logs = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            LocalDate date = firstDate.plusDays((long) index * stepDays);
            logs.add(new HabitLog(habit, user, date, date.atTime(12, 0), AUDIT_TIME));
        }
        habitLogRepository.saveAll(logs);
    }

    private String createDailyHabit(String token, String name, LocalDate startDate) throws Exception {
        HabitRequest request = new HabitRequest(
                name,
                "Achievement test",
                HabitCategory.HEALTH.name(),
                "target",
                "#6C5CE7",
                HabitFrequency.DAILY,
                Set.of(),
                startDate,
                null
        );
        MvcResult result = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/id").asText();
    }

    private String createGoal(String token, String title, GoalType type, int target,
                              LocalDate startDate, LocalDate deadline, List<UUID> habitIds) throws Exception {
        GoalRequest request = new GoalRequest(title, "Achievement test", type, target,
                startDate, deadline, habitIds);
        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
        return "created";
    }

    private ResultActions complete(String token, String habitId, LocalDate date) throws Exception {
        var request = post("/api/v1/habits/" + habitId + "/complete")
                .header(HttpHeaders.AUTHORIZATION, bearer(token));
        if (date != null) {
            request.param("date", date.toString());
        }
        return mockMvc.perform(request);
    }

    private ResultActions undo(String token, String habitId, LocalDate date) throws Exception {
        var request = delete("/api/v1/habits/" + habitId + "/complete")
                .header(HttpHeaders.AUTHORIZATION, bearer(token));
        if (date != null) {
            request.param("date", date.toString());
        }
        return mockMvc.perform(request);
    }

    private void updateTimezone(String token, String timezone) throws Exception {
        JsonNode profile = getJson("/api/v1/users/me", token);
        LinkedHashMap<String, String> body = new LinkedHashMap<>();
        body.put("fullName", profile.at("/fullName").asText());
        body.put("email", profile.at("/email").asText());
        body.put("timezone", timezone);
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private TestUser registerAndLogin() throws Exception {
        String email = "achievement-user-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Alex Morgan\",\"email\":\"" + email
                                + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        return new TestUser(email, login(email));
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestUser(String email, String token) {
    }
}
