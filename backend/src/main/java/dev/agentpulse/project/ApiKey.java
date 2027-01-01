package dev.agentpulse.project;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "api_keys")
@Getter @Setter @NoArgsConstructor
public class ApiKey {
    @Id private UUID id = UUID.randomUUID();
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(nullable = false) private String name;
    @Column(name = "key_prefix", nullable = false) private String keyPrefix;
    @Column(name = "key_hash", nullable = false, unique = true) private String keyHash;
    private boolean revoked;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    public boolean isUsable() { return !revoked && (expiresAt == null || expiresAt.isAfter(Instant.now())); }
}
