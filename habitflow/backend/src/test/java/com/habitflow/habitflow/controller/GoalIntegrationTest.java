package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.GoalRequest;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.GoalType;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.repository.GoalHabitRepository;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.closeTo;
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
@Import(GoalIntegrationTest.FixedClockConfig.class)
class GoalIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
    private static final LocalDate START = LocalDate.of(2026, 11, 20);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private GoalHabitRepository goalHabitRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void emptyStateCrudCancelAndDeleteWork() throws Exception {
        String token = login(registerUser(), PASSWORD);

        mockMvc.perform(get("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/goals/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalGoals").value(0))
                .andExpect(jsonPath("$.activeGoals").value(0))
                .andExpect(jsonPath("$.overallProgressPercentage").value(0.0));

        String habitId = createDailyHabit(token, "Daily reading");
        String goalId = createGoal(token, "Read daily", GoalType.DAILY, 2, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(habitId)));

        mockMvc.perform(get("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(goalId))
                .andExpect(jsonPath("$.title").value("Read daily"))
                .andExpect(jsonPath("$.goalType").value("DAILY"))
                .andExpect(jsonPath("$.targetValue").value(2))
                .andExpect(jsonPath("$.currentProgress").value(0))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.habits.length()").value(1))
                .andExpect(jsonPath("$.habits[0].habitId").value(habitId));

        String renamedHabit = createDailyHabit(token, "Evening walk");
        mockMvc.perform(put("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Walk daily", "Updated", GoalType.DAILY, 3, START,
                                LocalDate.of(2026, 12, 15), List.of(UUID.fromString(renamedHabit))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Walk daily"))
                .andExpect(jsonPath("$.targetValue").value(3))
                .andExpect(jsonPath("$.deadline").value("2026-12-15"))
                .andExpect(jsonPath("$.habits.length()").value(1))
                .andExpect(jsonPath("$.habits[0].habitId").value(renamedHabit));

        mockMvc.perform(get("/api/v1/goals")
                        .param("status", "ACTIVE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(patch("/api/v1/goals/" + goalId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(patch("/api/v1/goals/" + goalId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only active goals can be cancelled."));

        mockMvc.perform(delete("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Goal not found."));
    }

    @Test
    void dailyTargetUsesRealCompletionsAndSyncsAfterCompletionAndUndo() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String first = createDailyHabit(token, "Morning pages");
        String second = createDailyHabit(token, "Evening stretch");
        String goalId = createGoal(token, "Two habits today", GoalType.DAILY, 2, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(first), UUID.fromString(second)));

        // A single HabitLog must never be counted twice for the same habit/day.
        complete(token, first, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(0));

        complete(token, first, TODAY).andExpect(status().isCreated());
        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        complete(token, second, TODAY).andExpect(status().isCreated());
        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(2))
                .andExpect(jsonPath("$.progressPercentage").value(100.0))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        undo(token, second, TODAY).andExpect(status().isOk());
        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        complete(token, first, TODAY)
                .andExpect(status().isConflict());
    }

    @Test
    void readRefreshesZeroHabitGoalProgressAndStatus() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habitId = createDailyHabit(token, "Linked habit");
        String goalId = createGoal(token, "Past target", GoalType.DAILY, 1, START,
                LocalDate.of(2026, 11, 22), List.of(UUID.fromString(habitId)));

        complete(token, habitId, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Simulate a link being removed outside the goal API: the stored cache is now stale.
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                goalHabitRepository.deleteAllByHabitId(UUID.fromString(habitId)));

        getGoal(token, goalId)
                .andExpect(jsonPath("$.currentProgress").value(0))
                .andExpect(jsonPath("$.status").value("FAILED"));
    }

    @Test
    void weeklyMonthlyAndCustomTargetsUseTheirOwnWindowsAndSchedules() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String daily = createHabit(token, "Water", HabitCategory.HEALTH, HabitFrequency.DAILY,
                Set.of(), LocalDate.of(2026, 11, 1), null);
        String mondayWednesday = createHabit(token, "Mon/Wed workout", HabitCategory.FITNESS,
                HabitFrequency.WEEKLY, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                LocalDate.of(2026, 11, 16), null);

        // Weekly: previous ISO week completion is outside the current week window.
        String weeklyGoal = createGoal(token, "Workout this week", GoalType.WEEKLY, 1,
                LocalDate.of(2026, 11, 16), LocalDate.of(2026, 12, 31),
                List.of(UUID.fromString(mondayWednesday)));
        complete(token, mondayWednesday, LocalDate.of(2026, 11, 16)).andExpect(status().isCreated());
        getGoal(token, weeklyGoal).andExpect(jsonPath("$.currentProgress").value(0));
        complete(token, mondayWednesday, TODAY).andExpect(status().isCreated());
        getGoal(token, weeklyGoal)
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Monthly: current calendar month only.
        String monthlyGoal = createGoal(token, "November water", GoalType.MONTHLY, 2,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31),
                List.of(UUID.fromString(daily)));
        complete(token, daily, LocalDate.of(2026, 10, 31)).andExpect(status().isBadRequest());
        complete(token, daily, LocalDate.of(2026, 11, 1)).andExpect(status().isCreated());
        complete(token, daily, TODAY).andExpect(status().isCreated());
        getGoal(token, monthlyGoal)
                .andExpect(jsonPath("$.currentProgress").value(2))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Custom: the full inclusive [start, deadline] window.
        String customGoal = createGoal(token, "Custom sprint", GoalType.CUSTOM, 3,
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 30),
                List.of(UUID.fromString(daily)));
        getGoal(token, customGoal).andExpect(jsonPath("$.currentProgress").value(1));
        complete(token, daily, LocalDate.of(2026, 11, 21)).andExpect(status().isCreated());
        complete(token, daily, LocalDate.of(2026, 11, 22)).andExpect(status().isCreated());
        getGoal(token, customGoal)
                .andExpect(jsonPath("$.currentProgress").value(3))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void unscheduledDaysAreNotCountedAndDeadlineProducesFailedStatus() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String mondayWednesday = createHabit(token, "MWF routine", HabitCategory.HEALTH,
                HabitFrequency.WEEKLY, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                LocalDate.of(2026, 11, 16), null);

        String activeGoal = createGoal(token, "Two sessions this week", GoalType.WEEKLY, 2,
                LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30),
                List.of(UUID.fromString(mondayWednesday)));
        complete(token, mondayWednesday, TODAY).andExpect(status().isCreated());
        getGoal(token, activeGoal)
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.overdue").value(false));

        String missedGoal = createGoal(token, "Missed deadline", GoalType.DAILY, 1,
                START, LocalDate.of(2026, 11, 22), List.of(UUID.fromString(mondayWednesday)));
        getGoal(token, missedGoal)
                .andExpect(jsonPath("$.currentProgress").value(0))
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.overdue").value(true));
    }

    @Test
    void timezoneBoundaryUsesUserZoneForTodayAndDeadlines() throws Exception {
        String token = login(registerUser(), PASSWORD);
        // At 10:00 UTC this zone is already 2026-11-24.
        updateTimezone(token, "Pacific/Kiritimati");
        String habit = createDailyHabit(token, "Timezone habit");

        String completedGoal = createGoal(token, "Today in user zone", GoalType.DAILY, 1,
                START, LocalDate.of(2026, 11, 24), List.of(UUID.fromString(habit)));
        complete(token, habit, null).andExpect(status().isCreated());
        getGoal(token, completedGoal)
                .andExpect(jsonPath("$.timezone").value("Pacific/Kiritimati"))
                .andExpect(jsonPath("$.currentProgress").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        String failedGoal = createGoal(token, "Yesterday deadline", GoalType.DAILY, 1,
                START, LocalDate.of(2026, 11, 23), List.of(UUID.fromString(habit)));
        getGoal(token, failedGoal)
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.overdue").value(true));
    }

    @Test
    void validationHabitOwnershipAndUserIsolationAreEnforced() throws Exception {
        String owner = login(registerUser(), PASSWORD);
        String ownerHabit = createDailyHabit(owner, "Owner habit");
        String other = login(registerUser(), PASSWORD);
        String otherHabit = createDailyHabit(other, "Other habit");

        String goalId = createGoal(owner, "Owner goal", GoalType.DAILY, 1, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(ownerHabit)));

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Foreign", "desc", GoalType.DAILY, 1, START,
                                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(otherHabit))))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Habit not found."));

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Duplicate link", "desc", GoalType.DAILY, 1, START,
                                LocalDate.of(2026, 11, 30),
                                List.of(UUID.fromString(ownerHabit), UUID.fromString(ownerHabit))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.habitIdsUnique").exists());

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Bad target", "desc", GoalType.DAILY, 0, START,
                                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(ownerHabit))))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "No deadline", "desc", GoalType.CUSTOM, 1, START,
                                null, List.of(UUID.fromString(ownerHabit))))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Bad range", "desc", GoalType.DAILY, 1, START,
                                LocalDate.of(2026, 11, 19), List.of(UUID.fromString(ownerHabit))))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "No habits", "desc", GoalType.DAILY, 1, START,
                                LocalDate.of(2026, 11, 30), List.of()))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                "Hijack", "desc", GoalType.DAILY, 1, START,
                                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(otherHabit))))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/goals/" + goalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void summaryProvidesDashboardRollup() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String habit = createDailyHabit(token, "Summary habit");

        createGoal(token, "Active", GoalType.DAILY, 2, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(habit)));
        String completed = createGoal(token, "Completed", GoalType.DAILY, 1, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(habit)));
        complete(token, habit, TODAY).andExpect(status().isCreated());
        createGoal(token, "Failed", GoalType.DAILY, 1, START,
                LocalDate.of(2026, 11, 22), List.of(UUID.fromString(habit)));
        String cancelled = createGoal(token, "Cancelled", GoalType.DAILY, 2, START,
                LocalDate.of(2026, 11, 30), List.of(UUID.fromString(habit)));
        mockMvc.perform(patch("/api/v1/goals/" + cancelled + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/goals/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.totalGoals").value(4))
                .andExpect(jsonPath("$.activeGoals").value(1))
                .andExpect(jsonPath("$.completedGoals").value(1))
                .andExpect(jsonPath("$.failedGoals").value(1))
                .andExpect(jsonPath("$.cancelledGoals").value(1))
                .andExpect(jsonPath("$.overallProgressPercentage").value(closeTo(50.0, 0.01)))
                .andExpect(jsonPath("$.activeGoalsPreview.length()").value(1))
                .andExpect(jsonPath("$.upcomingDeadlines.length()").value(1))
                .andExpect(jsonPath("$.recentlyCompleted.length()").value(1))
                .andExpect(jsonPath("$.recentlyCompleted[0].id").value(completed));
    }

    @Test
    void goalEndpointsRequireJwt() throws Exception {
        mockMvc.perform(get("/api/v1/goals")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/goals/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/goals/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/goals/" + UUID.randomUUID() + "/cancel"))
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

    private org.springframework.test.web.servlet.ResultActions getGoal(String token, String goalId) throws Exception {
        return mockMvc.perform(get("/api/v1/goals/" + goalId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    private String createDailyHabit(String token, String name) throws Exception {
        return createHabit(token, name, HabitCategory.HEALTH, HabitFrequency.DAILY,
                Set.of(), START, null);
    }

    private String createHabit(String token, String name, HabitCategory category, HabitFrequency frequency,
                               Set<DayOfWeek> weekdays, LocalDate startDate, LocalDate endDate) throws Exception {
        HabitRequest request = new HabitRequest(name, "Goal test", category.name(), "target", "#6C5CE7",
                frequency, weekdays, startDate, endDate);
        MvcResult result = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/id").asText();
    }

    private String createGoal(String token, String title, GoalType type, int target, LocalDate startDate,
                              LocalDate deadline, List<UUID> habitIds) throws Exception {
        GoalRequest request = new GoalRequest(title, "Goal test", type, target, startDate, deadline, habitIds);
        MvcResult result = mockMvc.perform(post("/api/v1/goals")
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

    private org.springframework.test.web.servlet.ResultActions undo(String token, String habitId, LocalDate date) throws Exception {
        var request = delete("/api/v1/habits/" + habitId + "/complete")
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
        String email = "goal-user-" + UUID.randomUUID() + "@example.com";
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
