package com.habitflow.habitflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.dto.ChangePasswordRequest;
import com.habitflow.habitflow.dto.UpdateProfileRequest;
import com.habitflow.habitflow.dto.UpdateSettingsRequest;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserIntegrationTest {

    private static final String PASSWORD = "password123";
    /** A real 1x1 PNG: validation now decodes images, not just checks the signature. */
    private static final byte[] PNG_BYTES = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4XmP4z8DwHwAFAAH/NQZ7kgAAAABJRU5ErkJggg==");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void getProfileReturnsAuthenticatedUserWithoutPasswordHash() throws Exception {
        String email = registerUser();
        String token = login(email, PASSWORD);

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Alex Morgan"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void updateProfilePersistsNameEmailAndTimezone() throws Exception {
        String email = registerUser();
        String token = login(email, PASSWORD);
        String newEmail = "updated-" + UUID.randomUUID() + "@example.com";

        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateProfileRequest("Taylor Reed", newEmail, "Asia/Kolkata"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Taylor Reed"))
                .andExpect(jsonPath("$.email").value(newEmail))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail));

        // The same token still authenticates, and the new email can be used to sign in.
        assertThat(login(newEmail, PASSWORD)).isNotBlank();
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String emailA = registerUser();
        String emailB = registerUser();
        String token = login(emailA, PASSWORD);

        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateProfileRequest("Alex Morgan", emailB, "UTC"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists."));
    }

    @Test
    void passwordChangeRequiresCurrentPasswordAndInvalidatesExistingTokens() throws Exception {
        String email = registerUser();
        String oldToken = login(email, PASSWORD);

        mockMvc.perform(put("/api/v1/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(oldToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChangePasswordRequest("wrong-password", "newPassword123", "newPassword123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect."));

        mockMvc.perform(put("/api/v1/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(oldToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChangePasswordRequest(PASSWORD, "newPassword123", "mismatch123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.confirmed").exists());

        mockMvc.perform(put("/api/v1/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(oldToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ChangePasswordRequest(PASSWORD, "newPassword123", "newPassword123"))))
                .andExpect(status().isNoContent());

        // Previously issued JWTs no longer authenticate.
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(oldToken)))
                .andExpect(status().isUnauthorized());

        String newToken = login(email, "newPassword123");
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(newToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void avatarUploadValidatesFilesAndStoresGeneratedNames() throws Exception {
        String email = registerUser();
        String token = login(email, PASSWORD);

        MvcResult uploaded = mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "../../evil.png", "image/png", PNG_BYTES))
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value("/api/v1/users/me/avatar"))
                .andReturn();
        JsonNode body = objectMapper.readTree(uploaded.getResponse().getContentAsString());
        assertThat(body.at("/avatarUrl").asText()).isNotBlank();

        String storedName = userRepository.findByEmailIgnoreCase(email).orElseThrow().getAvatarFileName();
        assertThat(storedName).doesNotContain("evil").doesNotContain("..").doesNotContain("/");

        mockMvc.perform(get("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(PNG_BYTES));

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only JPEG, PNG and WebP images are supported."));

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "fake.png", "image/png", "not a png".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The file contents do not match a JPEG, PNG or WebP image."));

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "huge.png", "image/png", new byte[2_097_153]))
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void settingsPersistAndAreIsolatedPerUser() throws Exception {
        String emailA = registerUser();
        String emailB = registerUser();
        String tokenA = login(emailA, PASSWORD);
        String tokenB = login(emailB, PASSWORD);

        mockMvc.perform(get("/api/v1/users/me/settings").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.notificationsEnabled").value(true))
                .andExpect(jsonPath("$.emailNotifications").value(true))
                .andExpect(jsonPath("$.dailyReminder").value(true))
                .andExpect(jsonPath("$.weeklySummary").value(false));

        mockMvc.perform(put("/api/v1/users/me/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSettingsRequest(
                                "light", "Europe/London", false, true, false, true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("light"))
                .andExpect(jsonPath("$.weeklySummary").value(true));

        mockMvc.perform(get("/api/v1/users/me/settings").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("light"))
                .andExpect(jsonPath("$.timezone").value("Europe/London"))
                .andExpect(jsonPath("$.notificationsEnabled").value(false))
                .andExpect(jsonPath("$.dailyReminder").value(false));

        // User B keeps their own untouched defaults.
        mockMvc.perform(get("/api/v1/users/me/settings").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.weeklySummary").value(false));

        // Profile timezone follows the saved preference.
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Europe/London"));
    }

    @Test
    void invalidSettingsAreRejected() throws Exception {
        String token = login(registerUser(), PASSWORD);

        mockMvc.perform(put("/api/v1/users/me/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSettingsRequest(
                                "solarized", "UTC", true, true, true, false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.theme").exists());

        mockMvc.perform(put("/api/v1/users/me/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSettingsRequest(
                                "dark", "Mars/Olympus_Mons", true, true, true, false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid timezone: Mars/Olympus_Mons"));
    }

    @Test
    void userEndpointsRequireJwtAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/users/me/settings"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG_BYTES)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, "Bearer bogus"))
                .andExpect(status().isUnauthorized());
    }

    private String registerUser() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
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
