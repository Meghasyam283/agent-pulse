package dev.agentpulse.trace;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpanRepository extends JpaRepository<Span, UUID> {
    List<Span> findByTraceIdOrderBySeqAsc(UUID traceId);
}
