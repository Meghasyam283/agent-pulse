package dev.agentpulse.project;

import dev.agentpulse.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {
    private static final SecureRandom RNG = new SecureRandom();
    private final ProjectRepository projects;
    private final AgentRepository agents;
    private final ApiKeyRepository keys;

    public ProjectService(ProjectRepository projects, AgentRepository agents, ApiKeyRepository keys) {
        this.projects = projects; this.agents = agents; this.keys = keys;
    }

    public Project requireProject(UUID id, UUID owner) {
        return projects.findByIdAndOwnerId(id, owner).orElseThrow(() -> ApiException.notFound("Project"));
    }

    public Agent requireAgent(UUID id, UUID owner) {
        return agents.findOwned(id, owner).orElseThrow(() -> ApiException.notFound("Agent"));
    }

    @Transactional
    public Project create(UUID owner, String name, String environment) {
        Project p = new Project();
        p.setOwnerId(owner); p.setName(name);
        if (environment != null && !environment.isBlank()) p.setEnvironment(environment);
        return projects.save(p);
    }

    @Transactional
    public Agent createAgent(UUID owner, UUID projectId, String name, String framework, String model, Map<String, Object> config) {
        requireProject(projectId, owner);
        Agent a = new Agent();
        a.setProjectId(projectId); a.setName(name); a.setFramework(framework); a.setModel(model);
        if (config != null) a.setConfig(config);
        return agents.save(a);
    }

    /** Returns the raw key once; only its SHA-256 hash is stored. */
    @Transactional
    public Map.Entry<ApiKey, String> createApiKey(UUID owner, UUID projectId, String name) {
        requireProject(projectId, owner);
        byte[] buf = new byte[24];
        RNG.nextBytes(buf);
        String raw = "ap_" + HexFormat.of().formatHex(buf);
        ApiKey k = new ApiKey();
        k.setProjectId(projectId); k.setName(name);
        k.setKeyPrefix(raw.substring(0, 10)); k.setKeyHash(hash(raw));
        return Map.entry(keys.save(k), raw);
    }

    @Transactional
    public void revokeApiKey(UUID owner, UUID projectId, UUID keyId) {
        requireProject(projectId, owner);
        ApiKey k = keys.findByIdAndProjectId(keyId, projectId).orElseThrow(() -> ApiException.notFound("API key"));
        k.setRevoked(true);
    }

    @Transactional
    public Agent updateAgent(UUID owner, UUID agentId, String name, String framework, String model, Map<String, Object> config) {
        Agent a = requireAgent(agentId, owner);
        if (name != null) a.setName(name);
        if (framework != null) a.setFramework(framework);
        if (model != null) a.setModel(model);
        if (config != null) a.setConfig(config);
        return a;
    }

    public static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
