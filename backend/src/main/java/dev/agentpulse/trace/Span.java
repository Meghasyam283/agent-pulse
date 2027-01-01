package dev.agentpulse.trace;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "spans")
@Getter @Setter @NoArgsConstructor
public class Span {
    @Id private UUID id = UUID.randomUUID();
    @Column(name = "trace_id", nullable = false) private UUID traceId;
    @Column(name = "parent_span_id") private UUID parentSpanId;
    @Column(nullable = false) private int seq;
    @Column(nullable = false) private String type;
    @Column(nullable = false) private String name;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") private Object input;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") private Object output;
    @Column(nullable = false) private String status = "SUCCESS";
    private String error;
    @Column(name = "duration_ms", nullable = false) private long durationMs;
    @Column(name = "input_tokens", nullable = false) private int inputTokens;
    @Column(name = "output_tokens", nullable = false) private int outputTokens;
}
