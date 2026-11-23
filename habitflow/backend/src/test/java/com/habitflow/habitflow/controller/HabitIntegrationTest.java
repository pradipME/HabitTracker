package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.HabitCategory;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.repository.HabitRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.DayOfWeek;
import java.time.LocalDate;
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
class HabitIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2026, 12, 31);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private HabitRepository habitRepository;

    @Test
    void createAndGetHabitReturnsCompleteResponse() throws Exception {
        String token = login(registerUser(), PASSWORD);

        String id = createHabit(token, request(
                "Morning walk", "30 minutes before work", HabitCategory.FITNESS,
                "dumbbell", "#6C5CE7", HabitFrequency.WEEKLY,
                Set.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                START, END
        ));

        mockMvc.perform(get("/api/v1/habits/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Morning walk"))
                .andExpect(jsonPath("$.description").value("30 minutes before work"))
                .andExpect(jsonPath("$.category").value("FITNESS"))
                .andExpect(jsonPath("$.icon").value("dumbbell"))
                .andExpect(jsonPath("$.color").value("#6C5CE7"))
                .andExpect(jsonPath("$.frequency").value("WEEKLY"))
                .andExpect(jsonPath("$.weekdays[0]").value("MONDAY"))
                .andExpect(jsonPath("$.weekdays[1]").value("WEDNESDAY"))
                .andExpect(jsonPath("$.weekdays[2]").value("FRIDAY"))
                .andExpect(jsonPath("$.startDate").value("2026-01-01"))
                .andExpect(jsonPath("$.endDate").value("2026-12-31"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void listSupportsSearchCategoryStatusSortingAndPagination() throws Exception {
        String token = login(registerUser(), PASSWORD);
        createHabit(token, request("Alpha Run", null, HabitCategory.FITNESS,
                "dumbbell", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));
        createHabit(token, request("Beta Read", null, HabitCategory.LEARNING,
                "book", "#2D9D78", HabitFrequency.CUSTOM, Set.of(DayOfWeek.TUESDAY), START, null));
        String archivedId = createHabit(token, request("Gamma Rest", null, HabitCategory.MINDFULNESS,
                "moon", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));
        mockMvc.perform(patch("/api/v1/habits/" + archivedId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/habits").param("search", "alp")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Alpha Run"));

        mockMvc.perform(get("/api/v1/habits").param("category", "LEARNING")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Beta Read"));

        mockMvc.perform(get("/api/v1/habits").param("status", "ARCHIVED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Gamma Rest"));

        mockMvc.perform(get("/api/v1/habits")
                        .param("sortBy", "name").param("direction", "asc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Alpha Run"))
                .andExpect(jsonPath("$.content[2].name").value("Gamma Rest"));

        mockMvc.perform(get("/api/v1/habits").param("page", "0").param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/v1/habits").param("page", "1").param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void searchEscapesLikeWildcardsSoTheyStayLiteral() throws Exception {
        String token = login(registerUser(), PASSWORD);
        createHabit(token, request("Read_Book", null, HabitCategory.LEARNING,
                "book", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));
        createHabit(token, request("ReadXBook", null, HabitCategory.LEARNING,
                "book", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));
        createHabit(token, request("50% done", null, HabitCategory.HEALTH,
                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), START, null));
        createHabit(token, request("500 done", null, HabitCategory.HEALTH,
                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), START, null));

        mockMvc.perform(get("/api/v1/habits").param("search", "Read_")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Read_Book"));

        mockMvc.perform(get("/api/v1/habits").param("search", "%")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("50% done"));

        mockMvc.perform(get("/api/v1/habits").param("search", "ReadX")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("ReadXBook"));
    }

    @Test
    void updateHabitPersistsChangesAndRejectsDuplicateName() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String firstId = createHabit(token, request("First habit", null, HabitCategory.HEALTH,
                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), START, null));
        createHabit(token, request("Second habit", null, HabitCategory.PERSONAL,
                "user", "#2D9D78", HabitFrequency.DAILY, Set.of(), START, null));

        mockMvc.perform(put("/api/v1/habits/" + firstId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "Updated habit", "New description", HabitCategory.LEARNING,
                                "book", "#6C5CE7", HabitFrequency.CUSTOM,
                                Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), START, END
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated habit"))
                .andExpect(jsonPath("$.category").value("LEARNING"))
                .andExpect(jsonPath("$.weekdays.length()").value(2));

        mockMvc.perform(put("/api/v1/habits/" + firstId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "second habit", null, HabitCategory.HEALTH,
                                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), START, null
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You already have a habit with this name."));

        mockMvc.perform(get("/api/v1/habits/" + firstId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated habit"));
    }

    @Test
    void deleteHabitRemovesIt() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String id = createHabit(token, request("Temporary", null, HabitCategory.OTHER,
                "target", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));

        mockMvc.perform(delete("/api/v1/habits/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/habits/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Habit not found."));
        assertThat(habitRepository.findById(UUID.fromString(id))).isEmpty();
    }

    @Test
    void archiveAndRestoreChangeStatus() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String id = createHabit(token, request("Archive me", null, HabitCategory.PRODUCTIVITY,
                "zap", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));

        mockMvc.perform(patch("/api/v1/habits/" + id + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(patch("/api/v1/habits/" + id + "/restore")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void invalidPayloadsAndQueryParametersAreRejected() throws Exception {
        String token = login(registerUser(), PASSWORD);

        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "  ", null, HabitCategory.HEALTH,
                                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), START, null
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "Bad color", null, HabitCategory.HEALTH,
                                "heart", "purple", HabitFrequency.DAILY, Set.of(), START, null
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.color").exists());

        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "No weekday", null, HabitCategory.HEALTH,
                                "heart", "#DC3545", HabitFrequency.WEEKLY, Set.of(), START, null
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.weekdaySelectionValid").exists());

        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "Bad range", null, HabitCategory.HEALTH,
                                "heart", "#DC3545", HabitFrequency.DAILY, Set.of(), END, START
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateRangeValid").exists());

        mockMvc.perform(get("/api/v1/habits").param("page", "-1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/habits").param("sortBy", "bogus")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/habits").param("category", "NOPE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crossUserAccessIsPrevented() throws Exception {
        String tokenA = login(registerUser(), PASSWORD);
        String tokenB = login(registerUser(), PASSWORD);
        String habitId = createHabit(tokenA, request("Private habit", null, HabitCategory.PERSONAL,
                "user", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null));

        mockMvc.perform(get("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "Hacked", null, HabitCategory.OTHER,
                                "target", "#6C5CE7", HabitFrequency.DAILY, Set.of(), START, null
                        ))))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/habits/" + habitId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/habits/" + habitId + "/restore")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Private habit"));
    }

    @Test
    void habitEndpointsRequireJwtAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/habits"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/v1/habits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/habits/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/v1/habits/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void schedulesGenerateSummariesAndNormalizeWeekdays() throws Exception {
        String token = login(registerUser(), PASSWORD);

        String dailyId = createHabit(token, request(
                "Daily water", null, HabitCategory.HEALTH,
                "droplet", "#0EA5E9", HabitFrequency.DAILY,
                Set.of(DayOfWeek.SUNDAY), START, null
        ));
        String weeklyId = createHabit(token, request(
                "Weekly review", null, HabitCategory.PRODUCTIVITY,
                "sparkles", "#6C5CE7", HabitFrequency.WEEKLY,
                Set.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), START, END
        ));
        String customId = createHabit(token, request(
                "Custom workout", null, HabitCategory.FITNESS,
                "dumbbell", "#D97706", HabitFrequency.CUSTOM,
                Set.of(DayOfWeek.THURSDAY, DayOfWeek.TUESDAY), START, null
        ));

        mockMvc.perform(get("/api/v1/habits/" + dailyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekdays.length()").value(0))
                .andExpect(jsonPath("$.scheduleSummary").value("Every day"));

        mockMvc.perform(get("/api/v1/habits/" + weeklyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekdays[0]").value("MONDAY"))
                .andExpect(jsonPath("$.scheduleSummary")
                        .value("Weekly on Mon, Wed, Fri · until 31 Dec 2026"));

        mockMvc.perform(get("/api/v1/habits/" + customId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduleSummary").value("Custom days: Tue, Thu"));

        mockMvc.perform(put("/api/v1/habits/" + weeklyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(
                                "Weekly review", null, HabitCategory.PRODUCTIVITY,
                                "sparkles", "#6C5CE7", HabitFrequency.DAILY,
                                Set.of(DayOfWeek.MONDAY), START, null
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekdays.length()").value(0))
                .andExpect(jsonPath("$.scheduleSummary").value("Every day"));
    }

    private HabitRequest request(
            String name,
            String description,
            HabitCategory category,
            String icon,
            String color,
            HabitFrequency frequency,
            Set<DayOfWeek> weekdays,
            LocalDate startDate,
            LocalDate endDate
    ) {
        return new HabitRequest(
                name, description, category.name(), icon, color, frequency, weekdays, startDate, endDate
        );
    }

    private String createHabit(String token, HabitRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.at("/id").asText();
    }

    private String registerUser() throws Exception {
        String email = "habit-user-" + UUID.randomUUID() + "@example.com";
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
