package dev.agentpulse.sampleagent;

import dev.agentpulse.trace.TraceService.SpanIn;
import java.util.List;

/** Result of one agent execution: the reply plus the spans that explain how it got there. */
public record AgentRun(String response, List<SpanIn> spans, long durationMs, int inputTokens, int outputTokens, boolean error) {
    public List<String> toolNames() {
        return spans.stream().filter(s -> "TOOL".equals(s.type())).map(SpanIn::name).toList();
    }
}
