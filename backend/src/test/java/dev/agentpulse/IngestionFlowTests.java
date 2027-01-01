package dev.agentpulse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IngestionFlowTests {
    @Autowired MockMvc mvc;


    String register(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    String create(String url, String token, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void endToEnd_ingestIsRedactedIdempotentAndTenantScoped() throws Exception {
        String a = register("a-" + UUID.randomUUID() + "@test.dev");
        String b = register("b-" + UUID.randomUUID() + "@test.dev");

        String projectId = JsonPath.read(create("/api/v1/projects", a, "{\"name\":\"support\"}"), "$.id");
        String agentId = JsonPath.read(create("/api/v1/projects/" + projectId + "/agents", a,
                "{\"name\":\"support-agent\",\"model\":\"mock-llm\",\"config\":{\"temperature\":0}}"), "$.id");
        String apiKey = JsonPath.read(create("/api/v1/projects/" + projectId + "/api-keys", a, "{\"name\":\"ci\"}"), "$.key");

        String trace = "{\"agentId\":\"" + agentId + "\",\"traceId\":\"t-1\",\"status\":\"success\","
                + "\"input\":{\"message\":\"refund for jane@example.com\",\"password\":\"hunter2\"},"
                + "\"output\":\"Done\",\"durationMs\":1200,"
                + "\"spans\":[{\"type\":\"llm\",\"name\":\"plan\",\"inputTokens\":300,\"outputTokens\":100,\"durationMs\":800},"
                + "{\"type\":\"tool\",\"name\":\"getOrderDetails\",\"input\":{\"orderId\":\"A1\"},\"output\":{\"status\":\"PENDING\"}}]}";

        // no key -> 401
        mvc.perform(post("/api/v1/ingest/traces").contentType(MediaType.APPLICATION_JSON).content(trace))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/ingest/traces").header("X-API-Key", apiKey).contentType(MediaType.APPLICATION_JSON).content(trace))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputTokens").value(300))
                .andExpect(jsonPath("$.costUsd").value(0.00015 + 0.00015));

        // same traceId again -> 200, not duplicated
        mvc.perform(post("/api/v1/ingest/traces").header("X-API-Key", apiKey).contentType(MediaType.APPLICATION_JSON).content(trace))
                .andExpect(status().isOk());

        String list = mvc.perform(get("/api/v1/traces").header("Authorization", "Bearer " + a))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].input.password").value("[REDACTED]"))
                .andExpect(jsonPath("$[0].input.message").value("refund for [EMAIL]"))
                .andReturn().getResponse().getContentAsString();
        String traceId = JsonPath.read(list, "$[0].id");

        mvc.perform(get("/api/v1/traces/" + traceId).header("Authorization", "Bearer " + a))
                .andExpect(status().isOk()).andExpect(jsonPath("$.spans.length()").value(2))
                .andExpect(jsonPath("$.spans[1].name").value("getOrderDetails"));

        // another user sees nothing and cannot open the trace or project
        mvc.perform(get("/api/v1/traces").header("Authorization", "Bearer " + b))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/traces/" + traceId).header("Authorization", "Bearer " + b)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", "Bearer " + b)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized());
    }
}
