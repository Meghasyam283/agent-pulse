package dev.agentpulse.trace;

import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Own transaction boundary so a unique-constraint race can be caught by the caller and resolved. */
@Component
class TracePersister {
    private final TraceRepository traces;
    private final SpanRepository spans;

    TracePersister(TraceRepository traces, SpanRepository spans) { this.traces = traces; this.spans = spans; }

    @Transactional
    Trace save(Trace trace, List<Span> toSave) {
        traces.saveAndFlush(trace);
        spans.saveAll(toSave);
        return trace;
    }
}
