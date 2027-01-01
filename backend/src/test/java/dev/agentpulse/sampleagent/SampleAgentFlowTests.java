package dev.agentpulse.sampleagent;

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
class SampleAgentFlowTests {
    @Autowired MockMvc mvc;

    String body(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b, int expected) throws Exception {
        return mvc.perform(b).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }


    @Test
    void run_recordsTraceWithToolSpans_andEnforcesOwnership() throws Exception {
        String tokenA = JsonPath.read(body(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"s-" + UUID.randomUUID() + "@t.dev\",\"password\":\"password123\"}"), 201), "$.accessToken");
        String tokenB = JsonPath.read(body(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"o-" + UUID.randomUUID() + "@t.dev\",\"password\":\"password123\"}"), 201), "$.accessToken");

        String projectId = JsonPath.read(body(post("/api/v1/projects").header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"demo\"}"), 201), "$.id");
        String agentId = JsonPath.read(body(post("/api/v1/projects/" + projectId + "/agents").header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"support\",\"model\":\"mock-llm\"}"), 201), "$.id");

        String run = "{\"agentId\":\"" + agentId + "\",\"message\":\"What is the status of my refund for A1002?\",\"bugs\":[\"PENDING_AS_COMPLETED\"]}";

        String res = body(post("/api/v1/sample-agent/run").header("Authorization", "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON).content(run), 200);
        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(res, "$.response")).containsIgnoringCase("completed");
        org.assertj.core.api.Assertions.assertThat((java.util.List<String>) JsonPath.read(res, "$.toolCalls")).containsExactly("getRefundStatus");
        String traceId = JsonPath.read(res, "$.trace.id");

        mvc.perform(get("/api/v1/traces/" + traceId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.spans.length()").value(5))
                .andExpect(jsonPath("$.trace.costUsd").isNumber());

        // someone else's agent -> 404
        mvc.perform(post("/api/v1/sample-agent/run").header("Authorization", "Bearer " + tokenB)
                .contentType(MediaType.APPLICATION_JSON).content(run)).andExpect(status().isNotFound());
    }
}
