package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.repository.HabitLogRepository;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
@Import(TrackingIntegrationTest.FixedClockConfig.class)
class TrackingIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
    private static final LocalDate PAST_SATURDAY = LocalDate.of(2026, 11, 21);
    private static final LocalDate PAST_SUNDAY = LocalDate.of(2026, 11, 22);
    private static final LocalDate PAST_TUESDAY = LocalDate.of(2026, 11, 17);
    private static final LocalDate START = LocalDate.of(2026, 11, 1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private HabitLogRepository habitLogRepository;

    @Test
    void completingTodayCreatesOneLogAndFullProgress() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createHabit(token, "Morning walk", HabitCategory.HEALTH,
                HabitFrequency.DAILY, Set.of(), START, null);

        mockMvc.perform(post("/api/v1/habits/" + habitId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.habitId").value(habitId))
                .andExpect(jsonPath("$.habitName").value("Morning walk"))
                .andExpect(jsonPath("$.categoryName").value("Health"))
                .andExpect(jsonPath("$.completionDate").value("2026-11-23"))
                .andExpect(jsonPath("$.completedAt").value("2026-11-23T10:00:00"))
                .andExpect(jsonPath("$.id").isNotEmpty());

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-23"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.totalScheduled").value(1))
                .andExpect(jsonPath("$.completed").value(1))
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.percentage").value(100.0))
                .andExpect(jsonPath("$.habits.length()").value(1))
                .andExpect(jsonPath("$.habits[0].completed").value(true))
                .andExpect(jsonPath("$.habits[0].log.completedAt").value("2026-11-23T10:00:00"))
                .andExpect(jsonPath("$.completions.length()").value(1));
    }

    @Test
    void duplicateCompletionIsRejected() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Daily reading");

        complete(token, habitId, null).andExpect(status().isCreated());
        complete(token, habitId, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("This habit is already completed for that date."));

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void completionCanBeUndone() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Evening stretch");
        complete(token, habitId, null).andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/habits/" + habitId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habitId").value(habitId))
                .andExpect(jsonPath("$.completionDate").value("2026-11-23"));

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(0))
                .andExpect(jsonPath("$.pending").value(1))
                .andExpect(jsonPath("$.percentage").value(0.0));

        mockMvc.perform(delete("/api/v1/habits/" + habitId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("No completion was found for that habit and date."));
    }

    @Test
    void pastDatesCanBeTrackedIndependentlyOfToday() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Weekly reflection");

        complete(token, habitId, PAST_SATURDAY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completionDate").value("2026-11-21"));

        mockMvc.perform(get("/api/v1/tracking/date").param("date", "2026-11-21")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-21"))
                .andExpect(jsonPath("$.completed").value(1));

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(0))
                .andExpect(jsonPath("$.pending").value(1));
    }

    @Test
    void futureDatesAreRejected() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Future habit");

        complete(token, habitId, TODAY.plusDays(1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Future dates cannot be tracked."));

        mockMvc.perform(get("/api/v1/tracking/date").param("date", "2026-11-24")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/tracking/date")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Missing required parameter: date"));

        mockMvc.perform(get("/api/v1/habits/" + habitId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void completionValidatesWeeklyCustomAndDateRangeSchedules() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String weekly = createHabit(token, "Weekly plan", HabitCategory.PRODUCTIVITY,
                HabitFrequency.WEEKLY, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), START, null);
        String custom = createHabit(token, "Weekend walk", HabitCategory.FITNESS,
                HabitFrequency.CUSTOM, Set.of(DayOfWeek.THURSDAY, DayOfWeek.SATURDAY), START, null);
        String bounded = createHabit(token, "Bounded habit", HabitCategory.LEARNING,
                HabitFrequency.DAILY, Set.of(), START.plusDays(19), null);

        complete(token, weekly, TODAY).andExpect(status().isCreated());
        complete(token, weekly, PAST_TUESDAY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("This habit is not scheduled for that date."));

        complete(token, custom, PAST_SATURDAY).andExpect(status().isCreated());
        complete(token, custom, PAST_SUNDAY)
                .andExpect(status().isBadRequest());

        complete(token, bounded, PAST_TUESDAY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("This habit is not scheduled for that date."));
    }

    @Test
    void timezoneChangesTodayAndStoredCompletionDate() throws Exception {
        String email = registerUser();
        String zoneToken = login(email, PASSWORD);
        updateTimezone(zoneToken, email, "Pacific/Kiritimati");
        String zoneHabit = createDailyHabit(zoneToken, "Island habit");

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(zoneToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-24"))
                .andExpect(jsonPath("$.timezone").value("Pacific/Kiritimati"));

        complete(zoneToken, zoneHabit, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completionDate").value("2026-11-24"))
                .andExpect(jsonPath("$.completedAt").value("2026-11-24T00:00:00"));

        String utcToken = login(registerUser(), PASSWORD);
        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(utcToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-23"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
    }

    @Test
    void progressExcludesArchivedAndUnscheduledHabits() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String done = createDailyHabit(token, "Daily done");
        createDailyHabit(token, "Daily pending");
        createHabit(token, "Weekly off day", HabitCategory.HEALTH,
                HabitFrequency.WEEKLY, Set.of(DayOfWeek.FRIDAY), START, null);
        String archived = createDailyHabit(token, "Archived done");
        complete(token, done, null).andExpect(status().isCreated());
        complete(token, archived, null).andExpect(status().isCreated());

        mockMvc.perform(patch("/api/v1/habits/" + archived + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduled").value(2))
                .andExpect(jsonPath("$.completed").value(1))
                .andExpect(jsonPath("$.pending").value(1))
                .andExpect(jsonPath("$.percentage").value(50.0))
                .andExpect(jsonPath("$.habits.length()").value(2))
                .andExpect(jsonPath("$.completions.length()").value(1))
                .andExpect(jsonPath("$.completions[0].habitName").value("Daily done"));
    }

    @Test
    void trackingIsIsolatedBetweenUsers() throws Exception {
        String ownerToken = login(registerUser(), PASSWORD);
        String ownerHabit = createDailyHabit(ownerToken, "Private habit");
        String otherToken = login(registerUser(), PASSWORD);

        complete(otherToken, ownerHabit, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Habit not found."));

        mockMvc.perform(get("/api/v1/habits/" + ownerHabit + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/habits/" + ownerHabit + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduled").value(0))
                .andExpect(jsonPath("$.habits.length()").value(0));
    }

    @Test
    void allTrackingRoutesRequireJwt() throws Exception {
        String habitId = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/habits/" + habitId + "/complete"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/habits/" + habitId + "/complete"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/habits/" + habitId + "/logs"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tracking/today"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tracking/date").param("date", "2026-11-23"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tracking/history"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void historyReturnsCalendarReadyDailySummaries() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "History habit");
        complete(token, habitId, PAST_SATURDAY).andExpect(status().isCreated());
        complete(token, habitId, PAST_SUNDAY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/tracking/history")
                        .param("from", "2026-11-21")
                        .param("to", "2026-11-23")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-21"))
                .andExpect(jsonPath("$.to").value("2026-11-23"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.days[0].date").value("2026-11-21"))
                .andExpect(jsonPath("$.days[0].completed").value(1))
                .andExpect(jsonPath("$.days[0].percentage").value(100.0))
                .andExpect(jsonPath("$.days[0].completions[0].habitName").value("History habit"))
                .andExpect(jsonPath("$.days[1].completed").value(1))
                .andExpect(jsonPath("$.days[2].completed").value(0))
                .andExpect(jsonPath("$.days[2].percentage").value(0.0));

        mockMvc.perform(get("/api/v1/tracking/history")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-10-25"))
                .andExpect(jsonPath("$.to").value("2026-11-23"))
                .andExpect(jsonPath("$.days.length()").value(30));

        mockMvc.perform(get("/api/v1/tracking/history")
                        .param("from", "2026-11-23")
                        .param("to", "2026-11-21")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingHabitRemovesItsTrackingLogs() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Temporary habit");
        complete(token, habitId, null).andExpect(status().isCreated());

        MvcResult profile = mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode profileBody = objectMapper.readTree(profile.getResponse().getContentAsString());
        UUID userId = UUID.fromString(profileBody.at("/id").asText());

        mockMvc.perform(delete("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(habitLogRepository.findAllByHabitIdAndUserIdOrderByCompletionDateDesc(
                UUID.fromString(habitId), userId)).isEmpty();

        mockMvc.perform(get("/api/v1/tracking/today")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScheduled").value(0));
    }

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    private String createDailyHabit(String token, String name) throws Exception {
        return createHabit(token, name, HabitCategory.HEALTH, HabitFrequency.DAILY, Set.of(), START, null);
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
                name, "Tracked in integration tests", category.name(), "target", "#6C5CE7",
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

    private void updateTimezone(String token, String email, String timezone) throws Exception {
        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new java.util.LinkedHashMap<String, String>() {
                            {
                                put("fullName", "Alex Morgan");
                                put("email", email);
                                put("timezone", timezone);
                            }
                        })))
                .andExpect(status().isOk());
    }

    private String registerUser() throws Exception {
        String email = "tracking-user-" + UUID.randomUUID() + "@example.com";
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
