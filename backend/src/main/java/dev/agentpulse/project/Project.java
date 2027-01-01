package dev.agentpulse.project;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "projects")
@Getter @Setter @NoArgsConstructor
public class Project {
    @Id private UUID id = UUID.randomUUID();
    @Column(name = "owner_id", nullable = false) private UUID ownerId;
    @Column(nullable = false) private String name;
    @Column(nullable = false) private String environment = "development";
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
}
