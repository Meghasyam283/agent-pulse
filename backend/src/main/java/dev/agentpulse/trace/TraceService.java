package dev.agentpulse.trace;

import dev.agentpulse.common.ApiException;
import dev.agentpulse.project.Agent;
import dev.agentpulse.project.AgentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TraceService {

    public record SpanIn(@NotBlank String type, @NotBlank String name, Object input, Object output,
                         String status, String error, Long durationMs, Integer inputTokens, Integer outputTokens) {}

    public record TraceIn(@NotNull UUID agentId, @NotBlank String traceId, String status, Object input, Object output,
                          String model, Long durationMs, Integer inputTokens, Integer outputTokens,
                          UUID evaluationRunId, List<@Valid SpanIn> spans) {}

    public record Ingested(Trace trace, boolean created) {}

    private final TraceRepository traces;
    private final SpanRepository spans;
    private final AgentRepository agents;

    public TraceService(TraceRepository traces, SpanRepository spans, AgentRepository agents) {
        this.traces = traces; this.spans = spans; this.agents = agents;
    }

    /** Idempotent on (agentId, traceId); the agent must belong to the API key's project. */
    @Transactional
    public Ingested ingest(UUID projectId, TraceIn in) {
        Agent agent = agents.findById(in.agentId())
                .filter(a -> a.getProjectId().equals(projectId))
                .orElseThrow(() -> ApiException.notFound("Agent"));
        Optional<Trace> existing = traces.findByAgentIdAndExternalTraceId(agent.getId(), in.traceId());
        if (existing.isPresent()) return new Ingested(existing.get(), false);

        Trace t = new Trace();
        t.setAgentId(agent.getId());
        t.setExternalTraceId(in.traceId());
        t.setStatus(in.status() == null ? "SUCCESS" : in.status().toUpperCase());
        t.setInput(Redactor.redact(in.input()));
        t.setOutput(Redactor.redact(in.output()));
        t.setModel(in.model() != null ? in.model() : agent.getModel());
        t.setDurationMs(in.durationMs() == null ? 0 : in.durationMs());
        t.setEvaluationRunId(in.evaluationRunId());

        int inTok = 0, outTok = 0;
        List<Span> toSave = new ArrayList<>();
        int seq = 0;
        for (SpanIn s : in.spans() == null ? List.<SpanIn>of() : in.spans()) {
            Span sp = new Span();
            sp.setTraceId(t.getId()); sp.setSeq(seq++);
            sp.setType(s.type().toUpperCase()); sp.setName(s.name());
            sp.setInput(Redactor.redact(s.input())); sp.setOutput(Redactor.redact(s.output()));
            sp.setStatus(s.status() == null ? "SUCCESS" : s.status().toUpperCase());
            sp.setError(s.error() == null ? null : Redactor.redactString(s.error()));
            sp.setDurationMs(s.durationMs() == null ? 0 : s.durationMs());
            sp.setInputTokens(s.inputTokens() == null ? 0 : s.inputTokens());
            sp.setOutputTokens(s.outputTokens() == null ? 0 : s.outputTokens());
            inTok += sp.getInputTokens(); outTok += sp.getOutputTokens();
            toSave.add(sp);
        }
        t.setInputTokens(in.inputTokens() != null ? in.inputTokens() : inTok);
        t.setOutputTokens(in.outputTokens() != null ? in.outputTokens() : outTok);
        t.setCostUsd(CostCalculator.cost(t.getModel(), t.getInputTokens(), t.getOutputTokens()));
        traces.save(t);
        spans.saveAll(toSave);
        return new Ingested(t, true);
    }
}
