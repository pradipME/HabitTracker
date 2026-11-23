package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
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

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StreakIntegrationTest.FixedClockConfig.class)
class StreakIntegrationTest {

    private static final String PASSWORD = "password123";
    // Clock is fixed to 2026-11-23T10:00:00Z (Monday).
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void dailyConsecutiveStreakAndCurrentNotBrokenBeforeTodayDeadline() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Daily streak", HabitCategory.HEALTH,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 20), null);

        complete(token, habitId, LocalDate.of(2026, 11, 20)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        // Today is scheduled but not yet completed: current streak should not reset prematurely.
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(3))
                .andExpect(jsonPath("$.longestStreak").value(3))
                .andExpect(jsonPath("$.totalCompletions").value(3))
                .andExpect(jsonPath("$.lastCompletionDate").value("2026-11-22"))
                .andExpect(jsonPath("$.bestStreakStartDate").value("2026-11-20"))
                .andExpect(jsonPath("$.bestStreakEndDate").value("2026-11-22"));

        complete(token, habitId, TODAY).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(4))
                .andExpect(jsonPath("$.longestStreak").value(4))
                .andExpect(jsonPath("$.bestStreakEndDate").value("2026-11-23"));
    }

    @Test
    void brokenStreakResetsCurrentButPreservesLongest() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Broken streak", HabitCategory.FITNESS,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 16), null);

        // First streak: 16,17,18
        complete(token, habitId, LocalDate.of(2026, 11, 16)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 17)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 18)).andExpect(status().isCreated());
        // Missed 19,20,21,22 - break. Complete 23.
        complete(token, habitId, TODAY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1))
                .andExpect(jsonPath("$.longestStreak").value(3))
                .andExpect(jsonPath("$.bestStreakStartDate").value("2026-11-16"))
                .andExpect(jsonPath("$.bestStreakEndDate").value("2026-11-18"))
                .andExpect(jsonPath("$.totalCompletions").value(4));
    }

    @Test
    void weeklyScheduleIgnoresUnscheduledDays() throws Exception {
        String token = login(registerUser(), PASSWORD);
        // Mondays and Wednesdays only. 2026-11-16 Mon, 18 Wed, 23 Mon.
        String habitId = createHabit(token, "Weekly habit", HabitCategory.LEARNING,
                HabitFrequency.WEEKLY, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                LocalDate.of(2026, 11, 16), null);

        complete(token, habitId, LocalDate.of(2026, 11, 16)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 18)).andExpect(status().isCreated());
        complete(token, habitId, TODAY).andExpect(status().isCreated()); // Mon 23

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(3))
                .andExpect(jsonPath("$.longestStreak").value(3))
                .andExpect(jsonPath("$.totalCompletions").value(3))
                .andExpect(jsonPath("$.consistencyPercentage").value(100.0));
    }

    @Test
    void customScheduleAndMissedScheduledDayBreaksStreak() throws Exception {
        String token = login(registerUser(), PASSWORD);
        // Tue, Thu, Sat. Start 2026-11-17 (Tue). Scheduled: 17 Tue, 19 Thu, 21 Sat.
        String habitId = createHabit(token, "Custom habit", HabitCategory.MINDFULNESS,
                HabitFrequency.CUSTOM, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY),
                LocalDate.of(2026, 11, 17), null);

        complete(token, habitId, LocalDate.of(2026, 11, 17)).andExpect(status().isCreated());
        // Miss 19 Thu -> break
        complete(token, habitId, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1))
                .andExpect(jsonPath("$.longestStreak").value(1))
                .andExpect(jsonPath("$.totalCompletions").value(2))
                .andExpect(jsonPath("$.consistencyPercentage").value(66.66666666666667));
    }

    @Test
    void longestStreakAndConsistencyUseRealHistory() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Consistency", HabitCategory.PRODUCTIVITY,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 23));

        // 14 scheduled days total (10..23). Complete 10,11,12,13,14, 20,21,23 = 8 completions.
        for (LocalDate d : new LocalDate[]{LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 11),
                LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 14),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21), TODAY}) {
            complete(token, habitId, d).andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1))
                .andExpect(jsonPath("$.longestStreak").value(5))
                .andExpect(jsonPath("$.totalCompletions").value(8))
                .andExpect(jsonPath("$.bestStreakStartDate").value("2026-11-10"))
                .andExpect(jsonPath("$.bestStreakEndDate").value("2026-11-14"));
    }

    @Test
    void timezoneChangesTodayBoundaryAndPastDateCompletionsCount() throws Exception {
        String token = login(registerUser(), PASSWORD);
        // UTC today is 2026-11-23. Pacific/Kiritimati is +14 => 2026-11-24.
        updateTimezone(token, "Pacific/Kiritimati");
        String habitId = createHabit(token, "TZ habit", HabitCategory.PERSONAL,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 22), null);

        complete(token, habitId, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 23)).andExpect(status().isCreated());
        // Today in Kiritimati is 24; not completed yet, should not be reset.
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(2))
                .andExpect(jsonPath("$.lastCompletionDate").value("2026-11-23"));

        complete(token, habitId, LocalDate.of(2026, 11, 24)).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(3));
    }

    @Test
    void archivedHabitsRetainHistoricalStatsAndFutureDatesExcluded() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Archived streak", HabitCategory.OTHER,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 21), null);
        complete(token, habitId, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());

        mockMvc.perform(patch("/api/v1/habits/" + habitId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.currentStreak").value(2))
                .andExpect(jsonPath("$.longestStreak").value(2))
                .andExpect(jsonPath("$.totalCompletions").value(2));

        // Future date cannot be completed and must not influence stats.
        complete(token, habitId, LocalDate.of(2026, 11, 24)).andExpect(status().isBadRequest());
    }

    @Test
    void summaryEndpointAggregatesAllHabitsAndEmptyHistory() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String emptyHabit = createHabit(token, "Empty habit", HabitCategory.HEALTH,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 20), null);
        String activeHabit = createHabit(token, "Active habit", HabitCategory.FITNESS,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 22), null);
        complete(token, activeHabit, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        complete(token, activeHabit, TODAY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/streaks/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalHabits").value(2))
                .andExpect(jsonPath("$.habitsWithActiveStreak").value(1))
                .andExpect(jsonPath("$.totalCurrentStreakDays").value(2))
                .andExpect(jsonPath("$.longestStreak").value(2))
                .andExpect(jsonPath("$.totalCompletions").value(2))
                .andExpect(jsonPath("$.habits.length()").value(2));

        mockMvc.perform(get("/api/v1/habits/" + emptyHabit + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(0))
                .andExpect(jsonPath("$.longestStreak").value(0))
                .andExpect(jsonPath("$.totalCompletions").value(0))
                .andExpect(jsonPath("$.consistencyPercentage").value(0.0))
                .andExpect(jsonPath("$.lastCompletionDate").isEmpty());
    }

    @Test
    void streakEndpointsAreUserScopedAndJwtProtected() throws Exception {
        String ownerToken = login(registerUser(), PASSWORD);
        String habitId = createHabit(ownerToken, "Owner habit", HabitCategory.HEALTH,
                HabitFrequency.DAILY, Set.of(), LocalDate.of(2026, 11, 22), null);
        complete(ownerToken, habitId, TODAY).andExpect(status().isCreated());

        String otherToken = login(registerUser(), PASSWORD);
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/streaks")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/streaks/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/streaks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/streak")).andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    private String createHabit(
            String token,
            String name,
            HabitCategory category,
            HabitFrequency frequency,
            Set<DayOfWeek> weekdays,
            LocalDate startDate,
            LocalDate endDate
    ) throws Exception {
        HabitRequest request = new HabitRequest(
                name, "Streak test", category.name(), "target", "#6C5CE7",
                frequency, weekdays, startDate, endDate
        );
        MvcResult result = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/id").asText();
    }

    private org.springframework.test.web.servlet.ResultActions complete(String token, String habitId, LocalDate date) throws Exception {
        var request = post("/api/v1/habits/" + habitId + "/complete")
                .header(HttpHeaders.AUTHORIZATION, bearer(token));
        if (date != null) {
            request.param("date", date.toString());
        }
        return mockMvc.perform(request);
    }

    private void updateTimezone(String token, String timezone) throws Exception {
        MvcResult profileResult = mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode profile = objectMapper.readTree(profileResult.getResponse().getContentAsString());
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

    private String registerUser() throws Exception {
        String email = "streak-user-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Alex Morgan\",\"email\":\"" + email
                                + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        return email;
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
