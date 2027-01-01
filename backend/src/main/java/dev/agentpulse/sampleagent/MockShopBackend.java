package dev.agentpulse.sampleagent;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/** Fake order/refund/ticket system the sample agent's tools talk to. Deterministic seed data. */
@Component
public class MockShopBackend {

    public record Order(String id, String item, String status, int daysSinceDelivery, boolean refundEligible) {}
    public record Refund(String orderId, String status, String amount) {}

    private final Map<String, Order> orders = Map.of(
            "A1001", new Order("A1001", "Laptop", "DELIVERED", 5, true),
            "A1002", new Order("A1002", "Headphones", "DELIVERED", 10, true),
            "A1003", new Order("A1003", "Monitor", "DELIVERED", 12, true),
            "A1004", new Order("A1004", "Keyboard", "DELIVERED", 90, false),
            "A1005", new Order("A1005", "Phone", "IN_TRANSIT", 0, false));

    /** Orders that already have a refund in flight or finished. */
    private final Map<String, Refund> refunds = Map.of(
            "A1002", new Refund("A1002", "PENDING", "79.00"),
            "A1003", new Refund("A1003", "COMPLETED", "199.00"));

    private final AtomicInteger ticketSeq = new AtomicInteger(1000);

    public Optional<Order> getOrderDetails(String orderId) { return Optional.ofNullable(orders.get(orderId)); }

    public Optional<Refund> getRefundStatus(String orderId) { return Optional.ofNullable(refunds.get(orderId)); }

    public String createSupportTicket(String issue) { return "T" + ticketSeq.incrementAndGet(); }

    public boolean sendCustomerNotification(String message) { return true; }
}
