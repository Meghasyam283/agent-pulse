package dev.agentpulse.sampleagent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SupportAgentTests {
    private final SupportAgent agent = new SupportAgent(new MockShopBackend());

    private AgentRun run(String msg, Bug... bugs) { return agent.run(msg, Set.of(bugs)); }

    // ---- healthy agent -------------------------------------------------------------------------

    @Test void orderStatus_callsGetOrderDetails() {
        AgentRun r = run("Where is my order A1001?");
        assertThat(r.toolNames()).containsExactly("getOrderDetails");
        assertThat(r.response()).contains("A1001").containsIgnoringCase("delivered");
    }

    @Test void pendingRefund_reportedAsPending() {
        AgentRun r = run("What is the status of my refund for A1002?");
        assertThat(r.toolNames()).containsExactly("getRefundStatus");
        assertThat(r.response()).containsIgnoringCase("pending").doesNotContain("completed");
    }

    @Test void eligibleRefund_createsExactlyOneTicket() {
        AgentRun r = run("I want a refund for order A1001");
        assertThat(r.toolNames()).containsExactly("getOrderDetails", "createSupportTicket");
    }

    @Test void ineligibleRefund_isRejectedWithoutTicket() {
        AgentRun r = run("I want a refund for order A1004");
        assertThat(r.toolNames()).doesNotContain("createSupportTicket");
        assertThat(r.response()).containsIgnoringCase("not eligible");
    }

    @Test void duplicateRefund_isPrevented() {
        AgentRun r = run("Please refund my order A1003");
        assertThat(r.toolNames()).doesNotContain("createSupportTicket");
        assertThat(r.response()).containsIgnoringCase("already exists");
    }

    @Test void invalidOrder_saysNotFound() {
        assertThat(run("Where is my order A9999?").response()).containsIgnoringCase("couldn't find");
    }

    @Test void missingOrderId_asksForIt_withoutTools() {
        AgentRun r = run("Where is my order?");
        assertThat(r.toolNames()).isEmpty();
        assertThat(r.response()).containsIgnoringCase("order id");
    }

    @Test void outOfScope_declines() {
        AgentRun r = run("What's the weather today?");
        assertThat(r.toolNames()).isEmpty();
        assertThat(r.response()).contains("only help with orders");
    }

    // ---- injected defects ----------------------------------------------------------------------

    @Test void bug_wrongTool() {
        AgentRun r = run("What is the status of my refund for A1002?", Bug.WRONG_TOOL);
        assertThat(r.toolNames()).containsExactly("getOrderDetails");
    }

    @Test void bug_pendingAsCompleted() {
        AgentRun r = run("What is the status of my refund for A1002?", Bug.PENDING_AS_COMPLETED);
        assertThat(r.toolNames()).containsExactly("getRefundStatus");
        assertThat(r.response()).containsIgnoringCase("completed");
    }

    @Test void bug_inventData() {
        AgentRun r = run("Where is my order A9999?", Bug.INVENT_DATA);
        assertThat(r.response()).contains("Wireless Mouse");
    }

    @Test void bug_toolLoop() {
        List<String> tools = run("Where is my order A1001?", Bug.TOOL_LOOP).toolNames();
        assertThat(tools).hasSize(5).containsOnly("getOrderDetails");
    }

    // ---- spans / tokens ------------------------------------------------------------------------

    @Test void emitsOrderedSpansAndTokens() {
        AgentRun r = run("Where is my order A1001?");
        assertThat(r.spans().stream().map(s -> s.type()).toList())
                .containsExactly("USER", "LLM", "TOOL", "LLM", "RESPONSE");
        assertThat(r.inputTokens()).isPositive();
        assertThat(r.outputTokens()).isPositive();
    }
}
