package dev.agentpulse.trace;

import static dev.agentpulse.security.CurrentUser.id;

import dev.agentpulse.common.ApiException;
import dev.agentpulse.trace.TraceDtos.*;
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
    ResponseEntity<TraceDto> ingest(Authentication auth, @Valid @RequestBody TraceService.TraceIn body) {
        var r = service.ingest(UUID.fromString(auth.getName()), body.withoutRun());
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(TraceDto.of(r.trace()));
    }

    @GetMapping("/traces")
    List<TraceDto> list(@RequestParam(required = false) UUID agentId, @RequestParam(required = false) String status,
                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        if (status != null && !status.matches("(?i)SUCCESS|ERROR")) throw ApiException.badRequest("status must be SUCCESS or ERROR");
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
        return traces.findOwned(id(), agentId, status == null ? null : status.toUpperCase(), pageable).stream().map(TraceDto::of).toList();
    }

    @GetMapping("/traces/{traceId}")
    TraceDetail get(@PathVariable UUID traceId) {
        Trace t = traces.findOwnedById(traceId, id()).orElseThrow(() -> ApiException.notFound("Trace"));
        return new TraceDetail(TraceDto.of(t), spans.findByTraceIdOrderBySeqAsc(t.getId()).stream().map(SpanDto::of).toList());
    }
}
