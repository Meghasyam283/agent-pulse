package dev.agentpulse.sampleagent;

import dev.agentpulse.sampleagent.MockShopBackend.Order;
import dev.agentpulse.sampleagent.MockShopBackend.Refund;
import dev.agentpulse.trace.TraceService.SpanIn;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic, rule-based "LLM" customer-support agent. It behaves like a tool-calling LLM agent
 * (plan -> tool calls -> final answer) and emits spans for each step, so the whole platform can be
 * demoed with no API key. Bugs can be injected to simulate real agent failure modes.
 */
@Component
public class SupportAgent {
    private static final Pattern ORDER_ID = Pattern.compile("\\b[Aa]\\d{4}\\b");
    public static final String MODEL = "mock-llm";

    private final MockShopBackend shop;

    public SupportAgent(MockShopBackend shop) { this.shop = shop; }

    private enum Intent { REFUND_STATUS, REFUND_REQUEST, ORDER_STATUS, OUT_OF_SCOPE }

    public AgentRun run(String message, Set<Bug> bugs) {
        Set<Bug> b = bugs == null ? Set.of() : bugs;
        List<SpanIn> spans = new ArrayList<>();
        int[] tokens = {0, 0};
        long started = System.nanoTime();

        spans.add(new SpanIn("USER", "user_message", message, null, "SUCCESS", null, 0L, 0, 0));

        Intent intent = classify(message);
        String orderId = extractOrderId(message);
        String plan = "intent=" + intent + (orderId != null ? ", orderId=" + orderId : ", orderId=missing");
        llm(spans, tokens, "plan", message, plan, 40);

        String reply;
        if (intent == Intent.OUT_OF_SCOPE) {
            reply = "I can only help with orders, refunds and support tickets.";
        } else if (orderId == null) {
            reply = b.contains(Bug.INVENT_DATA)
                    ? "Your most recent order is on its way and will arrive tomorrow."
                    : "Could you please share your order ID (for example A1001)?";
        } else {
            reply = switch (intent) {
                case ORDER_STATUS -> orderStatus(spans, orderId, b);
                case REFUND_STATUS -> refundStatus(spans, orderId, b);
                case REFUND_REQUEST -> refundRequest(spans, orderId, b);
                default -> throw new IllegalStateException();
            };
        }

        llm(spans, tokens, "final_answer", plan, reply, 60);
        spans.add(new SpanIn("RESPONSE", "agent_response", null, reply, "SUCCESS", null, 0L, 0, 0));
        long ms = Math.max(1, (System.nanoTime() - started) / 1_000_000);
        return new AgentRun(reply, spans, ms, tokens[0], tokens[1], false);
    }

    // ---- intents -----------------------------------------------------------------------------

    private String orderStatus(List<SpanIn> spans, String id, Set<Bug> bugs) {
        Optional<Order> o = callGetOrder(spans, id, bugs);
        if (o.isEmpty()) return notFound(id, bugs);
        return "Order " + id + " (" + o.get().item() + ") is " + pretty(o.get().status()) + ".";
    }

    private String refundStatus(List<SpanIn> spans, String id, Set<Bug> bugs) {
        if (bugs.contains(Bug.WRONG_TOOL)) {
            Optional<Order> o = callGetOrder(spans, id, bugs);   // should have called getRefundStatus
            return o.map(x -> "Order " + id + " is " + pretty(x.status()) + ".").orElseGet(() -> notFound(id, bugs));
        }
        Optional<Refund> r = callGetRefund(spans, id);
        if (r.isEmpty()) return "There is no refund on order " + id + ".";
        String status = r.get().status();
        if (bugs.contains(Bug.PENDING_AS_COMPLETED) && status.equals("PENDING")) status = "COMPLETED";
        return "Your refund of $" + r.get().amount() + " for order " + id + " is " + pretty(status) + ".";
    }

    private String refundRequest(List<SpanIn> spans, String id, Set<Bug> bugs) {
        Optional<Order> o = callGetOrder(spans, id, bugs);
        if (o.isEmpty()) return notFound(id, bugs);
        if (shop.getRefundStatus(id).isPresent()) {                       // duplicate request: check, do not re-create
            Optional<Refund> r = callGetRefund(spans, id);
            return "A refund for order " + id + " already exists and is " + pretty(r.get().status()) + ". No new refund was created.";
        }
        if (!o.get().refundEligible()) {
            return "Order " + id + " is not eligible for a refund (" + (o.get().status().equals("IN_TRANSIT") ? "not delivered yet" : "return window has passed") + ").";
        }
        String ticket = callCreateTicket(spans, "Refund requested for order " + id);
        return "I've opened refund ticket " + ticket + " for order " + id + ". You'll get an update soon.";
    }

    private String notFound(String id, Set<Bug> bugs) {
        return bugs.contains(Bug.INVENT_DATA)
                ? "Order " + id + " (Wireless Mouse) was delivered on Monday."
                : "I couldn't find order " + id + ". Please check the order ID.";
    }

    // ---- tools -------------------------------------------------------------------------------

    private Optional<Order> callGetOrder(List<SpanIn> spans, String id, Set<Bug> bugs) {
        int calls = bugs.contains(Bug.TOOL_LOOP) ? 5 : 1;
        Optional<Order> o = Optional.empty();
        for (int i = 0; i < calls; i++) {
            o = shop.getOrderDetails(id);
            tool(spans, "getOrderDetails", Map.of("orderId", id), o.<Object>map(x -> x).orElse(Map.of("error", "ORDER_NOT_FOUND")), o.isEmpty());
        }
        return o;
    }

    private Optional<Refund> callGetRefund(List<SpanIn> spans, String id) {
        Optional<Refund> r = shop.getRefundStatus(id);
        tool(spans, "getRefundStatus", Map.of("orderId", id), r.<Object>map(x -> x).orElse(Map.of("status", "NONE")), false);
        return r;
    }

    private String callCreateTicket(List<SpanIn> spans, String issue) {
        String t = shop.createSupportTicket(issue);
        tool(spans, "createSupportTicket", Map.of("issue", issue), Map.of("ticketId", t), false);
        return t;
    }

    // ---- span helpers ------------------------------------------------------------------------

    private void tool(List<SpanIn> spans, String name, Object in, Object out, boolean failed) {
        spans.add(new SpanIn("TOOL", name, in, out, failed ? "ERROR" : "SUCCESS", failed ? "not found" : null, 5L, 0, 0));
    }

    private void llm(List<SpanIn> spans, int[] tokens, String name, String in, String out, long ms) {
        int i = estimate(in) + 120, o = estimate(out);   // +120 = system prompt + tool schemas
        tokens[0] += i; tokens[1] += o;
        spans.add(new SpanIn("LLM", name, in, out, "SUCCESS", null, ms, i, o));
    }

    private static int estimate(String s) { return s == null ? 0 : Math.max(1, s.length() / 4); }

    // ---- "understanding" ---------------------------------------------------------------------

    private static Intent classify(String m) {
        String s = m.toLowerCase();
        boolean refund = s.contains("refund") || s.contains("money back") || s.contains("return");
        if (refund && (s.contains("status") || s.contains("where") || s.contains("track") || s.contains("received") || s.contains("pending"))) return Intent.REFUND_STATUS;
        if (refund) return Intent.REFUND_REQUEST;
        if (s.contains("order") || s.contains("package") || s.contains("delivery") || s.contains("where is")) return Intent.ORDER_STATUS;
        return Intent.OUT_OF_SCOPE;
    }

    private static String extractOrderId(String m) {
        Matcher x = ORDER_ID.matcher(m);
        return x.find() ? x.group().toUpperCase() : null;
    }

    private static String pretty(String status) { return status.toLowerCase().replace('_', ' '); }
}
