package com.ds.mdp.eventsourcing;

import com.ds.mdp.common.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Order Aggregate that rebuilds its state from events.
 * This is the core of Event Sourcing - state is derived from events.
 */
public class OrderAggregate {

    private static final Logger log = LoggerFactory.getLogger(OrderAggregate.class);

    private String orderId;
    private String customerId;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private int version;

    public OrderAggregate() {
        this.version = 0;
    }

    /**
     * Rebuilds the aggregate state by replaying events.
     */
    public static OrderAggregate rebuild(List<DomainEvent> events) {
        OrderAggregate aggregate = new OrderAggregate();
        for (DomainEvent event : events) {
            aggregate.apply(event);
        }
        return aggregate;
    }

    /**
     * Applies a single event to update the aggregate state.
     */
    public void apply(DomainEvent event) {
        switch (event.getEventType()) {
            case "ORDER_CREATED" -> applyOrderCreated(event);
            case "ORDER_STATUS_CHANGED" -> applyStatusChanged(event);
            case "ORDER_AMOUNT_UPDATED" -> applyAmountUpdated(event);
            default -> log.warn("Unknown event type: {}", event.getEventType());
        }
        this.version = event.getVersion();
    }

    private void applyOrderCreated(DomainEvent event) {
        Map<String, Object> data = event.getData();
        this.orderId = event.getAggregateId();
        this.customerId = (String) data.get("customerId");
        this.totalAmount = new BigDecimal(data.get("totalAmount").toString());
        this.status = OrderStatus.CREATED;
    }

    private void applyStatusChanged(DomainEvent event) {
        Map<String, Object> data = event.getData();
        this.status = OrderStatus.valueOf((String) data.get("newStatus"));
    }

    private void applyAmountUpdated(DomainEvent event) {
        Map<String, Object> data = event.getData();
        this.totalAmount = new BigDecimal(data.get("newAmount").toString());
    }

    // Getters
    public String getOrderId() { return orderId; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public OrderStatus getStatus() { return status; }
    public int getVersion() { return version; }
}
