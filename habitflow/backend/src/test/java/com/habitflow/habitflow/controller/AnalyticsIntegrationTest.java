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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AnalyticsIntegrationTest.FixedClockConfig.class)
class AnalyticsIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23); // Monday, fixed clock

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void overviewCalculatesRealScheduledCompletedMissedAndConsistency() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String daily = createHabit(token, "Daily", HabitCategory.HEALTH, HabitFrequency.DAILY, Set.of(),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 23));
        // 4 scheduled days, 3 completed, 1 missed
        complete(token, daily, LocalDate.of(2026, 11, 20)).andExpect(status().isCreated());
        complete(token, daily, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());
        complete(token, daily, LocalDate.of(2026, 11, 23)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2026-11-20")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-20"))
                .andExpect(jsonPath("$.to").value("2026-11-23"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.totalScheduledHabits").value(4))
                .andExpect(jsonPath("$.totalCompletedHabits").value(3))
                .andExpect(jsonPath("$.totalMissedHabits").value(1))
                .andExpect(jsonPath("$.overallCompletionPercentage").value(75.0))
                .andExpect(jsonPath("$.totalCompletionCount").value(3));
    }

    @Test
    void trendsSupportDailyWeeklyMonthlyAndUnscheduledDaysNotMissed() throws Exception {
        String token = login(registerUser(), PASSWORD);
        // Weekly habit on Mon/Wed only. In 2026-11-16..2026-11-23, scheduled Mon16,Wed18,Mon23 = 3.
        String weekly = createHabit(token, "Weekly", HabitCategory.FITNESS, HabitFrequency.WEEKLY,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalDate.of(2026, 11, 16), null);
        complete(token, weekly, LocalDate.of(2026, 11, 16)).andExpect(status().isCreated());
        complete(token, weekly, LocalDate.of(2026, 11, 23)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/analytics/trends")
                        .param("from", "2026-11-16")
                        .param("to", "2026-11-23")
                        .param("period", "DAY")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("DAY"))
                .andExpect(jsonPath("$.points.length()").value(8))
                .andExpect(jsonPath("$.points[0].scheduled").value(1)) // Mon 16
                .andExpect(jsonPath("$.points[0].completed").value(1))
                .andExpect(jsonPath("$.points[1].scheduled").value(0)) // Tue 17 unscheduled
                .andExpect(jsonPath("$.points[1].missed").value(0));

        mockMvc.perform(get("/api/v1/analytics/trends")
                        .param("from", "2026-11-16")
                        .param("to", "2026-11-23")
                        .param("period", "WEEK")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("WEEK"))
                .andExpect(jsonPath("$.points.length()").value(2));

        mockMvc.perform(get("/api/v1/analytics/trends")
                        .param("from", "2026-10-01")
                        .param("to", "2026-11-23")
                        .param("period", "MONTH")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("MONTH"))
                .andExpect(jsonPath("$.points.length()").value(2));
    }

    @Test
    void habitPerformanceAndSummaryReturnBestAndLeastConsistent() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String good = createHabit(token, "Good habit", HabitCategory.LEARNING, HabitFrequency.DAILY, Set.of(),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 23));
        String weak = createHabit(token, "Weak habit", HabitCategory.OTHER, HabitFrequency.DAILY, Set.of(),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 23));
        for (LocalDate d : new LocalDate[]{LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 22), TODAY}) {
            complete(token, good, d).andExpect(status().isCreated());
        }
        complete(token, weak, LocalDate.of(2026, 11, 20)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/analytics/habits")
                        .param("from", "2026-11-20")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habits.length()").value(2))
                .andExpect(jsonPath("$.bestPerforming[0].habitName").value("Good habit"))
                .andExpect(jsonPath("$.leastConsistent[0].habitName").value("Weak habit"));

        mockMvc.perform(get("/api/v1/analytics/summary")
                        .param("from", "2026-11-20")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.totalScheduledHabits").value(8))
                .andExpect(jsonPath("$.dailyTrend.length()").value(4))
                .andExpect(jsonPath("$.weeklyTrend.length()").value(2))
                .andExpect(jsonPath("$.monthlyTrend.length()").value(1))
                .andExpect(jsonPath("$.bestPerforming[0].habitName").value("Good habit"));
    }

    @Test
    void archivedHabitsIncludedAndTimezoneRespected() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Archived analytics", HabitCategory.PERSONAL, HabitFrequency.DAILY, Set.of(),
                LocalDate.of(2026, 11, 21), null);
        complete(token, habitId, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());
        complete(token, habitId, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        mockMvc.perform(patch("/api/v1/habits/" + habitId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2026-11-21")
                        .param("to", "2026-11-22")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedHabits").value(1))
                .andExpect(jsonPath("$.totalCompletedHabits").value(2));

        // Timezone boundary: Kiritimati (+14) makes "today" 2026-11-24.
        String tzToken = login(registerUser(), PASSWORD);
        updateTimezone(tzToken, "Pacific/Kiritimati");
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("period", "DAY")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tzToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.to").value("2026-11-24"))
                .andExpect(jsonPath("$.timezone").value("Pacific/Kiritimati"));
    }

    @Test
    void emptyDataCustomRangeValidationAndUserIsolation() throws Exception {
        String token = login(registerUser(), PASSWORD);
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2026-11-20")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduledHabits").value(0))
                .andExpect(jsonPath("$.overallCompletionPercentage").value(0.0));

        mockMvc.perform(get("/api/v1/analytics/trends")
                        .param("from", "2026-11-23")
                        .param("to", "2026-11-20")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("to", "2099-01-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        String owner = login(registerUser(), PASSWORD);
        String habit = createHabit(owner, "Owner only", HabitCategory.HEALTH, HabitFrequency.DAILY, Set.of(),
                LocalDate.of(2026, 11, 23), null);
        complete(owner, habit, TODAY).andExpect(status().isCreated());

        String other = login(registerUser(), PASSWORD);
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2026-11-23")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCompletionCount").value(0))
                .andExpect(jsonPath("$.totalScheduledHabits").value(0));
    }

    @Test
    void analyticsEndpointsRequireJwt() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/trends")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/habits")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/summary")).andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    private String createHabit(String token, String name, HabitCategory category, HabitFrequency frequency,
                               Set<DayOfWeek> weekdays, LocalDate startDate, LocalDate endDate) throws Exception {
        HabitRequest request = new HabitRequest(name, "Analytics test", category.name(), "target", "#6C5CE7",
                frequency, weekdays, startDate, endDate);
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
        if (date != null) request.param("date", date.toString());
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
        String email = "analytics-user-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Alex Morgan\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        return email;
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
