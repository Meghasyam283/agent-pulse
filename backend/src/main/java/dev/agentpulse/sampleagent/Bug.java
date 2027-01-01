package dev.agentpulse.sampleagent;

/** Defects that can be injected into the sample agent to prove agent-pulse detects them. */
public enum Bug {
    /** Calls getOrderDetails when the customer asks about a refund. */
    WRONG_TOOL,
    /** Reports a PENDING refund as completed. */
    PENDING_AS_COMPLETED,
    /** Invents order details when no order is found or no id was given. */
    INVENT_DATA,
    /** Calls the same tool repeatedly. */
    TOOL_LOOP
}
