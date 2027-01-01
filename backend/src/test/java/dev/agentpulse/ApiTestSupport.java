package dev.agentpulse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestSupport {
    @Autowired protected MockMvc mvc;

    protected record Setup(String token, String projectId, String agentId, String apiKey, String keyId) {}

    protected String json(String url, String token, String body, int expectedStatus) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req).andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
    }

    protected String register() throws Exception {
        return register("u-" + UUID.randomUUID() + "@test.dev");
    }

    protected String register(String email) throws Exception {
        return JsonPath.read(json("/api/v1/auth/register", null,
                "{\"email\":\"" + email + "\",\"password\":\"password123\"}", 201), "$.accessToken");
    }

    protected Setup setup() throws Exception {
        String token = register();
        String projectId = JsonPath.read(json("/api/v1/projects", token, "{\"name\":\"p\"}", 201), "$.id");
        String agentId = JsonPath.read(json("/api/v1/projects/" + projectId + "/agents", token,
                "{\"name\":\"a\",\"model\":\"mock-llm\"}", 201), "$.id");
        String key = json("/api/v1/projects/" + projectId + "/api-keys", token, "{\"name\":\"k\"}", 201);
        return new Setup(token, projectId, agentId, JsonPath.read(key, "$.key"), JsonPath.read(key, "$.id"));
    }

    protected ResultActions ingest(Setup s, String body) throws Exception {
        return mvc.perform(post("/api/v1/ingest/traces").header("X-API-Key", s.apiKey())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected String trace(Setup s, String traceId) {
        return "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"" + traceId + "\",\"spans\":[{\"type\":\"llm\",\"name\":\"x\"}]}";
    }

    protected ResultActions authGet(String url, String token) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url).header("Authorization", "Bearer " + token));
    }
}
