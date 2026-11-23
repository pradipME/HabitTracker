package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.CategoryRequest;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.entity.HabitFrequency;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryIntegrationTest {

    private static final String PASSWORD = "password123";
    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void builtInCategoriesRemainAvailableForEveryUser() throws Exception {
        String token = login(registerUser(), PASSWORD);

        mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[0].id").value("HEALTH"))
                .andExpect(jsonPath("$[0].name").value("Health"))
                .andExpect(jsonPath("$[0].custom").value(false))
                .andExpect(jsonPath("$[6].id").value("OTHER"));
    }

    @Test
    void categoryCrudPersistsAndListsOwnedCategories() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String id = createCategory(token, "Reading", "book", "#0EA5E9");

        mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[7].id").value(id))
                .andExpect(jsonPath("$[7].name").value("Reading"))
                .andExpect(jsonPath("$[7].icon").value("book"))
                .andExpect(jsonPath("$[7].color").value("#0EA5E9"))
                .andExpect(jsonPath("$[7].custom").value(true))
                .andExpect(jsonPath("$[7].createdAt").isNotEmpty());

        mockMvc.perform(put("/api/v1/categories/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Deep reading", "brain", "#2D9D78"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Deep reading"))
                .andExpect(jsonPath("$.icon").value("brain"))
                .andExpect(jsonPath("$.color").value("#2D9D78"));

        mockMvc.perform(delete("/api/v1/categories/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));
    }

    @Test
    void duplicateAndReservedCategoryNamesAreRejected() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String id = createCategory(token, "Focus", "target", "#6C5CE7");

        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("  focus  ", "zap", "#6C5CE7"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You already have a category with this name."));

        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Health", "heart", "#DC3545"))))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/categories/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("FOCUS", "zap", "#6C5CE7"))))
                .andExpect(status().isOk());
    }

    @Test
    void categoriesAreIsolatedPerUser() throws Exception {
        String tokenA = login(registerUser(), PASSWORD);
        String tokenB = login(registerUser(), PASSWORD);
        String categoryId = createCategory(tokenA, "Private category", "moon", "#6C5CE7");

        mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));

        mockMvc.perform(put("/api/v1/categories/" + categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Hacked", "zap", "#6C5CE7"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Category not found."));

        mockMvc.perform(delete("/api/v1/categories/" + categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(habitRequest(categoryId))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/habits").param("category", categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletionIsBlockedUntilDependentHabitsAreReassigned() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String categoryId = createCategory(token, "Creative", "sparkles", "#EC4899");

        MvcResult created = mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(habitRequest(categoryId))))
                .andExpect(status().isCreated())
                .andReturn();
        String habitId = objectMapper.readTree(created.getResponse().getContentAsString())
                .at("/id").asText();

        mockMvc.perform(delete("/api/v1/categories/" + categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "This category is used by 1 habit(s). Reassign them before deleting it."));

        mockMvc.perform(delete("/api/v1/categories/" + categoryId)
                        .param("reassignTo", "HEALTH")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/habits/" + habitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("HEALTH"))
                .andExpect(jsonPath("$.categoryName").value("Health"));

        mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));
    }

    @Test
    void habitsCanUseAndFilterByCustomCategories() throws Exception {
        String token = login(registerUser(), PASSWORD);
        String categoryId = createCategory(token, "Writing", "book", "#0EA5E9");
        mockMvc.perform(post("/api/v1/habits")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(habitRequest(categoryId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value(categoryId))
                .andExpect(jsonPath("$.categoryName").value("Writing"))
                .andExpect(jsonPath("$.categoryColor").value("#0EA5E9"));

        mockMvc.perform(get("/api/v1/habits").param("category", categoryId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Journal"));

        mockMvc.perform(get("/api/v1/habits").param("category", "HEALTH")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void invalidCategoryPayloadsAndJwtProtectionAreEnforced() throws Exception {
        String token = login(registerUser(), PASSWORD);

        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("  ", "book", "#6C5CE7"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Bad icon", "rocket", "#6C5CE7"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.icon").exists());

        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Bad color", "book", "purple"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.color").exists());

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/categories/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    private HabitRequest habitRequest(String category) {
        return new HabitRequest(
                "Journal", "Write each morning", category, "book", "#6C5CE7",
                HabitFrequency.DAILY, Set.of(), START, null
        );
    }

    private String createCategory(String token, String name, String icon, String color) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest(name, icon, color))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.at("/id").asText();
    }

    private String registerUser() throws Exception {
        String email = "category-user-" + UUID.randomUUID() + "@example.com";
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
