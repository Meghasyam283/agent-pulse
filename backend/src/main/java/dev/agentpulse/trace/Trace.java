package dev.agentpulse.trace;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "traces")
@Getter @Setter @NoArgsConstructor
public class Trace {
    @Id private UUID id = UUID.randomUUID();
    @Column(name = "agent_id", nullable = false) private UUID agentId;
    @Column(name = "external_trace_id", nullable = false) private String externalTraceId;
    @Column(nullable = false) private String status;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") private Object input;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") private Object output;
    @Column(name = "duration_ms", nullable = false) private long durationMs;
    @Column(name = "input_tokens", nullable = false) private int inputTokens;
    @Column(name = "output_tokens", nullable = false) private int outputTokens;
    @Column(name = "cost_usd", nullable = false) private BigDecimal costUsd = BigDecimal.ZERO;
    private String model;
    @Column(name = "evaluation_run_id") private UUID evaluationRunId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
}
