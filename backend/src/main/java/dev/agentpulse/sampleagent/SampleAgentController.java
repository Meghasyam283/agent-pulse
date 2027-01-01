package dev.agentpulse.sampleagent;

import static dev.agentpulse.security.CurrentUser.id;

import dev.agentpulse.project.Agent;
import dev.agentpulse.project.ProjectService;
import dev.agentpulse.trace.Trace;
import dev.agentpulse.trace.TraceDtos.TraceDto;
import dev.agentpulse.trace.TraceService;
import dev.agentpulse.trace.TraceService.TraceIn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/** Lets you poke the built-in demo agent and see the resulting trace in the explorer. */
@RestController
@RequestMapping("/api/v1/sample-agent")
public class SampleAgentController {
    record RunRequest(@NotNull UUID agentId, @NotBlank String message, Set<Bug> bugs) {}
    record RunResponse(String response, List<String> toolCalls, TraceDto trace) {}

    private final SupportAgent agent;
    private final ProjectService projects;
    private final TraceService traces;

    public SampleAgentController(SupportAgent agent, ProjectService projects, TraceService traces) {
        this.agent = agent; this.projects = projects; this.traces = traces;
    }

    @PostMapping("/run")
    RunResponse run(@Valid @RequestBody RunRequest r) {
        Agent a = projects.requireAgent(r.agentId(), id());
        AgentRun run = agent.run(r.message(), r.bugs());
        Trace t = traces.ingest(a.getProjectId(), new TraceIn(
                a.getId(), "sample-" + UUID.randomUUID(), run.error() ? "ERROR" : "SUCCESS",
                r.message(), run.response(), SupportAgent.MODEL, run.durationMs(),
                run.inputTokens(), run.outputTokens(), null, run.spans())).trace();
        return new RunResponse(run.response(), run.toolNames(), TraceDto.of(t));
    }

    @GetMapping("/bugs")
    Bug[] bugs() { return Bug.values(); }
}
