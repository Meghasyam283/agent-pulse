package dev.agentpulse.project;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "agents")
@Getter @Setter @NoArgsConstructor
public class Agent {
    @Id private UUID id = UUID.randomUUID();
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(nullable = false) private String name;
    private String framework;
    private String model;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> config = new HashMap<>();
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
}
