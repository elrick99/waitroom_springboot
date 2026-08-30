package com.gestattente.waitingroom.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestattente.waitingroom.AbstractIntegrationTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Verrouille en dur le comportement de {@link OrganizationScope} : un utilisateur d'une
 * organisation ne doit jamais pouvoir lire ni modifier une ressource d'une autre organisation via
 * un endpoint {@code /.../{id}}, même en connaissant l'UUID exact (404, jamais 403, pour ne pas
 * confirmer l'existence de la ressource ailleurs). Formalise en test permanent la vérification
 * faite manuellement (curl, deux organisations réelles) lors de l'ajout de ce contrôle.
 */
class OrganizationScopeIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void crossTenantAccessIsDeniedOnEveryByIdEndpoint() throws Exception {
        String tokenA = registerOrganization("Scope Org A").get("accessToken").asText();

        JsonNode orgB = registerOrganization("Scope Org B");
        String tokenB = orgB.get("accessToken").asText();
        UUID orgBId = UUID.fromString(orgB.get("user").get("organizationId").asText());
        UUID userBId = UUID.fromString(orgB.get("user").get("id").asText());

        UUID serviceId = UUID.fromString(postAs(tokenB, "/api/v1/services", Map.of(
                        "name", "Guichet", "code", "SVC", "prefix", "S", "priorityEnabled", false, "priorityRatio", 1,
                        "estimatedServiceTime", 5, "ticketResetStrategy", "DAILY", "ticketStartNumber", 1,
                        "ticketNumberPadding", 3, "noShowTimeoutSeconds", 300))
                .get("id").asText());

        UUID counterId = UUID.fromString(postAs(tokenB, "/api/v1/counters", Map.of(
                        "name", "Guichet 1", "code", "C1", "serviceIds", List.of(serviceId.toString())))
                .get("id").asText());

        JsonNode queues = getAs(tokenB, "/api/v1/queues");
        UUID queueId = UUID.fromString(queues.get(0).get("id").asText());

        UUID ticketId = UUID.fromString(postAs(tokenB, "/api/v1/tickets", Map.of("serviceId", serviceId.toString()))
                .get("id").asText());

        UUID appointmentId = UUID.fromString(postAs(tokenB, "/api/v1/appointments", Map.of(
                        "serviceId", serviceId.toString(),
                        "customerName", "Client Test",
                        "customerPhone", "0600000000",
                        "scheduledAt", Instant.now().plus(1, ChronoUnit.DAYS).toString()))
                .get("id").asText());

        UUID displayId = UUID.fromString(postAs(tokenB, "/api/v1/displays", Map.of(
                        "name", "Écran 1", "serviceIds", List.of(serviceId.toString())))
                .get("id").asText());

        // --- Lecture cross-tenant : 404 partout ---
        assertNotFoundAs(tokenA, get("/api/v1/organizations/" + orgBId));
        assertNotFoundAs(tokenA, get("/api/v1/users/" + userBId));
        assertNotFoundAs(tokenA, get("/api/v1/services/" + serviceId));
        assertNotFoundAs(tokenA, get("/api/v1/counters/" + counterId));
        assertNotFoundAs(tokenA, get("/api/v1/queues/" + queueId));
        assertNotFoundAs(tokenA, get("/api/v1/tickets/" + ticketId));
        assertNotFoundAs(tokenA, get("/api/v1/appointments/" + appointmentId));
        assertNotFoundAs(tokenA, get("/api/v1/displays/" + displayId + "/state"));

        // --- Mutation cross-tenant : 404 partout (jamais appliquée) ---
        assertNotFoundAs(tokenA, put("/api/v1/services/" + serviceId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "name", "Piraté", "priorityEnabled", false, "priorityRatio", 1, "estimatedServiceTime", 5,
                        "ticketResetStrategy", "DAILY", "ticketNumberPadding", 3, "noShowTimeoutSeconds", 300))));
        assertNotFoundAs(tokenA, patch("/api/v1/queues/" + queueId + "/pause"));
        assertNotFoundAs(tokenA, post("/api/v1/tickets/" + ticketId + "/cancel"));
        assertNotFoundAs(tokenA, patch("/api/v1/appointments/" + appointmentId + "/cancel"));
        assertNotFoundAs(tokenA, delete("/api/v1/displays/" + displayId));
        assertNotFoundAs(tokenA, post("/api/v1/counters/" + counterId + "/login-agent"));

        // --- Le même appel, avec le bon token, réussit (pas de faux positif) ---
        mockMvc.perform(get("/api/v1/services/" + serviceId).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations/" + orgBId).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk());
    }

    private void assertNotFoundAs(String token, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private JsonNode registerOrganization(String name) throws Exception {
        String code = "SCOPE-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = Map.of(
                "organizationName", name,
                "organizationCode", code,
                "timezone", "Europe/Paris",
                "adminEmail", "admin-" + code.toLowerCase() + "@example.com",
                "adminPassword", "SuperSecret123",
                "adminFirstName", "Admin",
                "adminLastName", name);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register-organization")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }

    private JsonNode postAs(String token, String path, Map<String, ?> body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }

    private JsonNode getAs(String token, String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }
}
