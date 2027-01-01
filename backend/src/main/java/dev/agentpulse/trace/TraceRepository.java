package dev.agentpulse.trace;

import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TraceRepository extends JpaRepository<Trace, UUID> {
    Optional<Trace> findByAgentIdAndExternalTraceId(UUID agentId, String externalTraceId);

    @Query("select t from Trace t where t.agentId in (select a.id from Agent a join Project p on p.id = a.projectId where p.ownerId = :owner) "
         + "and (:agentId is null or t.agentId = :agentId) and (:status is null or t.status = :status) order by t.createdAt desc")
    List<Trace> findOwned(UUID owner, UUID agentId, String status, Pageable page);

    @Query("select t from Trace t where t.id = :id and t.agentId in (select a.id from Agent a join Project p on p.id = a.projectId where p.ownerId = :owner)")
    Optional<Trace> findOwnedById(UUID id, UUID owner);
}
