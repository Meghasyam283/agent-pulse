package dev.agentpulse.trace;

import static dev.agentpulse.security.CurrentUser.id;

import dev.agentpulse.common.ApiException;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class TraceController {
    private final TraceService service;
    private final TraceRepository traces;
    private final SpanRepository spans;

    public TraceController(TraceService service, TraceRepository traces, SpanRepository spans) {
        this.service = service; this.traces = traces; this.spans = spans;
    }

    /** SDK ingestion (API key auth). 201 when stored, 200 when the traceId was already ingested. */
    @PostMapping("/ingest/traces")
    ResponseEntity<Trace> ingest(Authentication auth, @Valid @RequestBody TraceService.TraceIn body) {
        var r = service.ingest(UUID.fromString(auth.getName()), body);
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(r.trace());
    }

    @GetMapping("/traces")
    List<Trace> list(@RequestParam(required = false) UUID agentId, @RequestParam(required = false) String status,
                     @RequestParam(defaultValue = "50") int limit) {
        return traces.findOwned(id(), agentId, status == null ? null : status.toUpperCase(), PageRequest.of(0, Math.min(limit, 200)));
    }

    record TraceDetail(Trace trace, List<Span> spans) {}

    @GetMapping("/traces/{traceId}")
    TraceDetail get(@PathVariable UUID traceId) {
        Trace t = traces.findOwnedById(traceId, id()).orElseThrow(() -> ApiException.notFound("Trace"));
        return new TraceDetail(t, spans.findByTraceIdOrderBySeqAsc(t.getId()));
    }
}
