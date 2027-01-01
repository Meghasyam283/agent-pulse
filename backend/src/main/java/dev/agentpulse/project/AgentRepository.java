package dev.agentpulse.project;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AgentRepository extends JpaRepository<Agent, UUID> {
    List<Agent> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    /** Tenant-scoped lookup: the agent only resolves if its project belongs to the user. */
    @Query("select a from Agent a where a.id = :id and a.projectId in (select p.id from Project p where p.ownerId = :ownerId)")
    Optional<Agent> findOwned(UUID id, UUID ownerId);
}
