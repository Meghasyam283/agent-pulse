package dev.agentpulse.trace;

import dev.agentpulse.common.ApiException;
import dev.agentpulse.project.Agent;
import dev.agentpulse.project.AgentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class TraceService {
    public static final int MAX_SPANS = 500;

    public record SpanIn(@NotBlank @Pattern(regexp = "(?i)LLM|TOOL|USER|RESPONSE|OTHER", message = "must be LLM, TOOL, USER, RESPONSE or OTHER") String type,
                         @NotBlank @Size(max = 120) String name, Object input, Object output,
                         @Pattern(regexp = "(?i)SUCCESS|ERROR", message = "must be SUCCESS or ERROR") String status,
                         @Size(max = 4000) String error,
                         @PositiveOrZero Long durationMs, @PositiveOrZero Integer inputTokens, @PositiveOrZero Integer outputTokens) {}

    public record TraceIn(@NotNull UUID agentId, @NotBlank @Size(max = 100) String traceId,
                          @Pattern(regexp = "(?i)SUCCESS|ERROR", message = "must be SUCCESS or ERROR") String status,
                          Object input, Object output, @Size(max = 80) String model,
                          @PositiveOrZero Long durationMs, @PositiveOrZero Integer inputTokens, @PositiveOrZero Integer outputTokens,
                          UUID evaluationRunId,
                          @Size(max = MAX_SPANS) List<@Valid SpanIn> spans) {
        /** Public ingestion must not let a client attach a trace to an arbitrary evaluation run. */
        public TraceIn withoutRun() {
            return new TraceIn(agentId, traceId, status, input, output, model, durationMs, inputTokens, outputTokens, null, spans);
        }
    }

    public record Ingested(Trace trace, boolean created) {}

    private final TraceRepository traces;
    private final AgentRepository agents;
    private final TracePersister persister;

    public TraceService(TraceRepository traces, AgentRepository agents, TracePersister persister) {
        this.traces = traces; this.agents = agents; this.persister = persister;
    }

    /** Idempotent on (agentId, traceId), including under concurrent retries; the agent must belong to the key's project. */
    public Ingested ingest(UUID projectId, TraceIn in) {
        Agent agent = agents.findById(in.agentId())
                .filter(a -> a.getProjectId().equals(projectId))
                .orElseThrow(() -> ApiException.notFound("Agent"));
        Optional<Trace> existing = traces.findByAgentIdAndExternalTraceId(agent.getId(), in.traceId());
        if (existing.isPresent()) return new Ingested(existing.get(), false);

        Trace t = build(agent, in);
        List<Span> spans = buildSpans(t, in);
        try {
            return new Ingested(persister.save(t, spans), true);
        } catch (DataIntegrityViolationException race) {
            // a concurrent request with the same traceId won; return its row instead of failing
            return traces.findByAgentIdAndExternalTraceId(agent.getId(), in.traceId())
                    .map(x -> new Ingested(x, false)).orElseThrow(() -> race);
        }
    }

    private Trace build(Agent agent, TraceIn in) {
        Trace t = new Trace();
        t.setAgentId(agent.getId());
        t.setExternalTraceId(in.traceId());
        t.setStatus(in.status() == null ? "SUCCESS" : in.status().toUpperCase());
        t.setInput(Redactor.redact(in.input()));
        t.setOutput(Redactor.redact(in.output()));
        t.setModel(in.model() != null ? in.model() : agent.getModel());
        t.setDurationMs(in.durationMs() == null ? 0 : in.durationMs());
        t.setEvaluationRunId(in.evaluationRunId());
        return t;
    }

    private List<Span> buildSpans(Trace t, TraceIn in) {
        List<Span> out = new ArrayList<>();
        int seq = 0, inTok = 0, outTok = 0;
        for (SpanIn s : in.spans() == null ? List.<SpanIn>of() : in.spans()) {
            Span sp = new Span();
            sp.setTraceId(t.getId()); sp.setSeq(seq++);
            sp.setType(s.type().toUpperCase()); sp.setName(s.name());
            sp.setInput(Redactor.redact(s.input())); sp.setOutput(Redactor.redact(s.output()));
            sp.setStatus(s.status() == null ? "SUCCESS" : s.status().toUpperCase());
            sp.setError(Redactor.redactString(s.error()));
            sp.setDurationMs(s.durationMs() == null ? 0 : s.durationMs());
            sp.setInputTokens(s.inputTokens() == null ? 0 : s.inputTokens());
            sp.setOutputTokens(s.outputTokens() == null ? 0 : s.outputTokens());
            inTok += sp.getInputTokens(); outTok += sp.getOutputTokens();
            out.add(sp);
        }
        t.setInputTokens(in.inputTokens() != null ? in.inputTokens() : inTok);
        t.setOutputTokens(in.outputTokens() != null ? in.outputTokens() : outTok);
        t.setCostUsd(CostCalculator.cost(t.getModel(), t.getInputTokens(), t.getOutputTokens()));
        return out;
    }
}
