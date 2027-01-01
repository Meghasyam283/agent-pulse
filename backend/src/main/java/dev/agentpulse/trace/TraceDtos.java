package dev.agentpulse.trace;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API shapes. Entities never leave the service layer. */
public final class TraceDtos {
    private TraceDtos() {}

    public record TraceDto(UUID id, UUID agentId, String traceId, String status, Object input, Object output,
                           long durationMs, int inputTokens, int outputTokens, BigDecimal costUsd, String model,
                           UUID evaluationRunId, Instant createdAt) {
        public static TraceDto of(Trace t) {
            return new TraceDto(t.getId(), t.getAgentId(), t.getExternalTraceId(), t.getStatus(), t.getInput(), t.getOutput(),
                    t.getDurationMs(), t.getInputTokens(), t.getOutputTokens(), t.getCostUsd(), t.getModel(),
                    t.getEvaluationRunId(), t.getCreatedAt());
        }
    }

    public record SpanDto(UUID id, int seq, String type, String name, Object input, Object output, String status,
                          String error, long durationMs, int inputTokens, int outputTokens) {
        public static SpanDto of(Span s) {
            return new SpanDto(s.getId(), s.getSeq(), s.getType(), s.getName(), s.getInput(), s.getOutput(), s.getStatus(),
                    s.getError(), s.getDurationMs(), s.getInputTokens(), s.getOutputTokens());
        }
    }

    public record TraceDetail(TraceDto trace, List<SpanDto> spans) {}
}
