package dev.agentpulse.project;

import static dev.agentpulse.security.CurrentUser.id;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ProjectController {
    record CreateProject(@NotBlank String name, String environment) {}
    record CreateAgent(@NotBlank String name, String framework, String model, Map<String, Object> config) {}
    record CreateKey(@NotBlank String name) {}
    record ProjectDto(UUID id, String name, String environment, Instant createdAt) {
        static ProjectDto of(Project p) { return new ProjectDto(p.getId(), p.getName(), p.getEnvironment(), p.getCreatedAt()); }
    }
    record AgentDto(UUID id, UUID projectId, String name, String framework, String model, Map<String, Object> config, Instant createdAt) {
        static AgentDto of(Agent a) { return new AgentDto(a.getId(), a.getProjectId(), a.getName(), a.getFramework(), a.getModel(), a.getConfig(), a.getCreatedAt()); }
    }
    record ApiKeyDto(UUID id, String name, String prefix, boolean revoked, Instant createdAt, String key) {
        static ApiKeyDto of(ApiKey k, String raw) { return new ApiKeyDto(k.getId(), k.getName(), k.getKeyPrefix(), k.isRevoked(), k.getCreatedAt(), raw); }
    }

    private final ProjectService service;
    private final ProjectRepository projects;
    private final AgentRepository agents;
    private final ApiKeyRepository keys;

    public ProjectController(ProjectService s, ProjectRepository p, AgentRepository a, ApiKeyRepository k) {
        this.service = s; this.projects = p; this.agents = a; this.keys = k;
    }

    @PostMapping("/projects") @ResponseStatus(HttpStatus.CREATED)
    ProjectDto create(@Valid @RequestBody CreateProject r) { return ProjectDto.of(service.create(id(), r.name(), r.environment())); }

    @GetMapping("/projects")
    List<ProjectDto> list() { return projects.findByOwnerIdOrderByCreatedAtDesc(id()).stream().map(ProjectDto::of).toList(); }

    @GetMapping("/projects/{id}")
    ProjectDto get(@PathVariable UUID id) { return ProjectDto.of(service.requireProject(id, id())); }

    @PostMapping("/projects/{id}/agents") @ResponseStatus(HttpStatus.CREATED)
    AgentDto createAgent(@PathVariable UUID id, @Valid @RequestBody CreateAgent r) {
        return AgentDto.of(service.createAgent(id(), id, r.name(), r.framework(), r.model(), r.config()));
    }

    @GetMapping("/projects/{id}/agents")
    List<AgentDto> agents(@PathVariable UUID id) {
        service.requireProject(id, id());
        return agents.findByProjectIdOrderByCreatedAtDesc(id).stream().map(AgentDto::of).toList();
    }

    @GetMapping("/agents/{id}")
    AgentDto agent(@PathVariable UUID id) { return AgentDto.of(service.requireAgent(id, id())); }

    @PostMapping("/projects/{id}/api-keys") @ResponseStatus(HttpStatus.CREATED)
    ApiKeyDto createKey(@PathVariable UUID id, @Valid @RequestBody CreateKey r) {
        var e = service.createApiKey(id(), id, r.name());
        return ApiKeyDto.of(e.getKey(), e.getValue());
    }

    @GetMapping("/projects/{id}/api-keys")
    List<ApiKeyDto> listKeys(@PathVariable UUID id) {
        service.requireProject(id, id());
        return keys.findByProjectIdOrderByCreatedAtDesc(id).stream().map(k -> ApiKeyDto.of(k, null)).toList();
    }
}
