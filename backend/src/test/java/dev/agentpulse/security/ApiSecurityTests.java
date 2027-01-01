package dev.agentpulse.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import dev.agentpulse.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ApiSecurityTests extends ApiTestSupport {

    @Test void wrongPassword_is401Json_andSameAsUnknownUser() throws Exception {
        String email = "w-" + java.util.UUID.randomUUID() + "@test.dev";
        register(email);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid credentials"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@test.dev\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    @Test void login_withCorrectPassword_works_andEmailIsCaseInsensitive() throws Exception {
        String email = "Case-" + java.util.UUID.randomUUID() + "@Test.dev";
        register(email);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test void register_rejectsDuplicateWeakAndOversizedPasswords() throws Exception {
        String email = "d-" + java.util.UUID.randomUUID() + "@test.dev";
        register(email);
        json("/api/v1/auth/register", null, "{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"password123\"}", 409);
        json("/api/v1/auth/register", null, "{\"email\":\"x@test.dev\",\"password\":\"short\"}", 400);
        json("/api/v1/auth/register", null, "{\"email\":\"not-an-email\",\"password\":\"password123\"}", 400);
        // 40 x 2-byte chars = 80 bytes > bcrypt's 72-byte limit (only 40 chars, so it passes @Size)
        json("/api/v1/auth/register", null, "{\"email\":\"y@test.dev\",\"password\":\"" + "é".repeat(40) + "\"}", 400);
    }

    @Test void missingOrGarbageToken_gets401Json() throws Exception {
        mvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/v1/projects").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test void ingest_rejectsMissingBadAndRevokedKeys_asJson() throws Exception {
        Setup s = setup();
        mvc.perform(post("/api/v1/ingest/traces").contentType(MediaType.APPLICATION_JSON).content(trace(s, "t")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("API key required"));
        mvc.perform(post("/api/v1/ingest/traces").header("X-API-Key", "ap_" + "0".repeat(48))
                .contentType(MediaType.APPLICATION_JSON).content(trace(s, "t"))).andExpect(status().isUnauthorized());
        // a dashboard JWT is not an ingestion credential
        mvc.perform(post("/api/v1/ingest/traces").header("Authorization", "Bearer " + s.token())
                .contentType(MediaType.APPLICATION_JSON).content(trace(s, "t"))).andExpect(status().isUnauthorized());

        ingest(s, trace(s, "ok-1")).andExpect(status().isCreated());
        mvc.perform(delete("/api/v1/projects/" + s.projectId() + "/api-keys/" + s.keyId()).header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isNoContent());
        ingest(s, trace(s, "ok-2")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid, revoked or expired API key"));
    }

    @Test void apiKey_cannotWriteToAnotherProjectsAgent() throws Exception {
        Setup a = setup(), b = setup();
        ingest(a, trace(b, "cross")).andExpect(status().isNotFound());   // agent of project B, key of project A
    }

    @Test void nobodyCanRevokeSomeoneElsesKey_orUpdateTheirAgent() throws Exception {
        Setup a = setup(), b = setup();
        mvc.perform(delete("/api/v1/projects/" + a.projectId() + "/api-keys/" + a.keyId()).header("Authorization", "Bearer " + b.token()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/agents/" + a.agentId()).header("Authorization", "Bearer " + b.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"hijacked\"}")).andExpect(status().isNotFound());
        ingest(a, trace(a, "still-works")).andExpect(status().isCreated());
    }

    @Test void ingestedTrace_cannotBeAttachedToAnEvaluationRun() throws Exception {
        Setup s = setup();
        String body = "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"run-attach\",\"evaluationRunId\":\"" + java.util.UUID.randomUUID() + "\"}";
        ingest(s, body).andExpect(status().isCreated()).andExpect(jsonPath("$.evaluationRunId").doesNotExist());
    }
}
