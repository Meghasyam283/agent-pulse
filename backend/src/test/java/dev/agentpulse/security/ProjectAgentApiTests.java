package dev.agentpulse.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import dev.agentpulse.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ProjectAgentApiTests extends ApiTestSupport {

    @Test void updateAgent_changesOnlyProvidedFields() throws Exception {
        Setup s = setup();
        mvc.perform(patch("/api/v1/agents/" + s.agentId()).header("Authorization", "Bearer " + s.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"renamed\",\"config\":{\"temperature\":0.2}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("renamed"))
                .andExpect(jsonPath("$.model").value("mock-llm")).andExpect(jsonPath("$.config.temperature").value(0.2));
        authGet("/api/v1/agents/" + s.agentId(), s.token()).andExpect(jsonPath("$.name").value("renamed"));
    }

    @Test void validation_rejectsBlankAndOversizedNames() throws Exception {
        String t = register();
        json("/api/v1/projects", t, "{\"name\":\"\"}", 400);
        json("/api/v1/projects", t, "{\"name\":\"" + "n".repeat(121) + "\"}", 400);
    }

    @Test void apiKeys_areShownOnce_andListedWithoutTheSecret() throws Exception {
        Setup s = setup();
        authGet("/api/v1/projects/" + s.projectId() + "/api-keys", s.token())
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].key").doesNotExist())
                .andExpect(jsonPath("$[0].prefix").isNotEmpty());
    }

    @Test void projectsAndAgentsAreListedPerOwner() throws Exception {
        Setup a = setup(), b = setup();
        authGet("/api/v1/projects", a.token()).andExpect(jsonPath("$.length()").value(1));
        authGet("/api/v1/projects/" + a.projectId() + "/agents", a.token()).andExpect(jsonPath("$.length()").value(1));
        authGet("/api/v1/projects/" + a.projectId() + "/agents", b.token()).andExpect(status().isNotFound());
        authGet("/api/v1/agents/" + a.agentId(), b.token()).andExpect(status().isNotFound());
    }

    @Test void unknownRoute_isNotA500_andHealthIsPublic() throws Exception {
        String t = register();
        authGet("/api/v1/nope", t).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
