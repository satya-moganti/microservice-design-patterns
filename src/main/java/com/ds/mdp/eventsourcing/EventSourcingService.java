package com.ds.mdp.eventsourcing;

import com.ds.mdp.common.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service demonstrating Event Sourcing operations.
 */
@Service
public class EventSourcingService {

    private static final Logger log = LoggerFactory.getLogger(EventSourcingService.class);

    private final EventStore eventStore;

    public EventSourcingService(EventStore eventStore) {
        this.eventStore = eventStore;
    }

    /**
     * Creates an order by appending an ORDER_CREATED event.
     */
    public String createOrder(String customerId, BigDecimal totalAmount) {
        String orderId = UUID.randomUUID().toString();
        int version = eventStore.getCurrentVersion(orderId) + 1;

        DomainEvent event = new DomainEvent(orderId, "ORDER_CREATED", version, Map.of(
                "customerId", customerId,
                "totalAmount", totalAmount.toString()
        ));

        eventStore.append(orderId, event);
        log.info("Event Sourcing: Order created with ID: {}", orderId);
        return orderId;
    }

    /**
     * Updates order status by appending an ORDER_STATUS_CHANGED event.
     */
    public void updateOrderStatus(String orderId, OrderStatus newStatus) {
        int version = eventStore.getCurrentVersion(orderId) + 1;

        DomainEvent event = new DomainEvent(orderId, "ORDER_STATUS_CHANGED", version, Map.of(
                "newStatus", newStatus.name()
        ));

        eventStore.append(orderId, event);
        log.info("Event Sourcing: Order {} status changed to {}", orderId, newStatus);
    }

    /**
     * Updates order amount by appending an ORDER_AMOUNT_UPDATED event.
     */
    public void updateOrderAmount(String orderId, BigDecimal newAmount) {
        int version = eventStore.getCurrentVersion(orderId) + 1;

        DomainEvent event = new DomainEvent(orderId, "ORDER_AMOUNT_UPDATED", version, Map.of(
                "newAmount", newAmount.toString()
        ));

        eventStore.append(orderId, event);
        log.info("Event Sourcing: Order {} amount updated to {}", orderId, newAmount);
    }

    /**
     * Rebuilds the current state of an order by replaying all events.
     */
    public OrderAggregate getOrderCurrentState(String orderId) {
        List<DomainEvent> events = eventStore.getEvents(orderId);
        if (events.isEmpty()) {
            return null;
        }
        return OrderAggregate.rebuild(events);
    }

    /**
     * Rebuilds the state of an order at a specific version (temporal query).
     */
    public OrderAggregate getOrderStateAtVersion(String orderId, int version) {
        List<DomainEvent> events = eventStore.getEventsUpToVersion(orderId, version);
        if (events.isEmpty()) {
            return null;
        }
        return OrderAggregate.rebuild(events);
    }

    /**
     * Gets the complete event history for an order.
     */
    public List<DomainEvent> getOrderHistory(String orderId) {
        return eventStore.getEvents(orderId);
    }

    /**
     * Gets all order IDs in the event store.
     */
    public List<String> getAllOrderIds() {
        return eventStore.getAllAggregateIds();
    }
}
