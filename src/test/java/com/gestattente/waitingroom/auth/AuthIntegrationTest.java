package com.gestattente.waitingroom.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestattente.waitingroom.AbstractIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registersOrganizationLogsInAndAccessesProtectedEndpoint() throws Exception {
        String orgCode = "IT-" + UUID.randomUUID().toString().substring(0, 8);
        String adminEmail = "admin-" + orgCode + "@example.com";

        Map<String, Object> registerBody = Map.of(
                "organizationName", "Integration Test Org",
                "organizationCode", orgCode,
                "timezone", "Europe/Paris",
                "adminEmail", adminEmail,
                "adminPassword", "SuperSecret123",
                "adminFirstName", "Test",
                "adminLastName", "Admin");

        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register-organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andReturn();

        JsonNode json = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String accessToken = json.at("/data/accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(adminEmail));

        // Re-inscrire le même code d'établissement doit échouer (unicité) avec une réponse
        // JSON structurée (GlobalExceptionHandler), pas une exception brute.
        mockMvc.perform(post("/api/v1/auth/register-organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerBody)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("ORGANIZATION_CODE_TAKEN"));
    }

    @Test
    void protectedEndpointRejectsRequestsWithoutAToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpointRejectsAnInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginWithWrongPasswordDoesNotIssueASession() throws Exception {
        String orgCode = "IT-LOGIN-" + UUID.randomUUID().toString().substring(0, 8);
        String adminEmail = "admin-" + orgCode + "@example.com";
        Map<String, Object> registerBody = Map.of(
                "organizationName", "Login Test Org",
                "organizationCode", orgCode,
                "timezone", "Europe/Paris",
                "adminEmail", adminEmail,
                "adminPassword", "SuperSecret123",
                "adminFirstName", "Test",
                "adminLastName", "Admin");
        mockMvc.perform(post("/api/v1/auth/register-organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerBody)))
                .andExpect(status().isCreated());

        Map<String, Object> badLogin = Map.of("email", adminEmail, "password", "WrongPassword");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }
}
