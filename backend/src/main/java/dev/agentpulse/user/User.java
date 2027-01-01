package dev.agentpulse.user;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor
public class User {
    @Id private UUID id = UUID.randomUUID();
    @Column(nullable = false, unique = true) private String email;
    @Column(name = "password_hash", nullable = false) private String passwordHash;
    @Column(name = "display_name") private String displayName;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
}
