package dev.agentpulse.project;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    Optional<ApiKey> findByKeyHash(String keyHash);
    List<ApiKey> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
