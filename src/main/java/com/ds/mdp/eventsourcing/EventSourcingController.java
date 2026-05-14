package com.ds.mdp.eventsourcing;

import com.ds.mdp.common.model.OrderStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST controller demonstrating the Event Sourcing pattern.
 */
@RestController
@RequestMapping("/api/event-sourcing")
public class EventSourcingController {

    private final EventSourcingService eventSourcingService;

    public EventSourcingController(EventSourcingService eventSourcingService) {
        this.eventSourcingService = eventSourcingService;
    }

    /**
     * Create an order (appends ORDER_CREATED event).
     */
    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Map<String, Object> request) {
        String customerId = (String) request.get("customerId");
        BigDecimal totalAmount = new BigDecimal(request.get("totalAmount").toString());

        String orderId = eventSourcingService.createOrder(customerId, totalAmount);

        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "message", "Order created via Event Sourcing",
                "eventsCount", 1
        ));
    }

    /**
     * Update order status (appends ORDER_STATUS_CHANGED event).
     */
    @PutMapping("/orders/{orderId}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable String orderId,
            @RequestParam OrderStatus status) {

        eventSourcingService.updateOrderStatus(orderId, status);
        OrderAggregate current = eventSourcingService.getOrderCurrentState(orderId);

        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "currentStatus", current.getStatus().name(),
                "version", current.getVersion()
        ));
    }

    /**
     * Update order amount (appends ORDER_AMOUNT_UPDATED event).
     */
    @PutMapping("/orders/{orderId}/amount")
    public ResponseEntity<Map<String, Object>> updateAmount(
            @PathVariable String orderId,
            @RequestParam BigDecimal amount) {

        eventSourcingService.updateOrderAmount(orderId, amount);
        OrderAggregate current = eventSourcingService.getOrderCurrentState(orderId);

        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "currentAmount", current.getTotalAmount(),
                "version", current.getVersion()
        ));
    }

    /**
     * Get current state (rebuilt from events).
     */
    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getCurrentState(@PathVariable String orderId) {
        OrderAggregate aggregate = eventSourcingService.getOrderCurrentState(orderId);
        if (aggregate == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(Map.of(
                "orderId", aggregate.getOrderId(),
                "customerId", aggregate.getCustomerId(),
                "totalAmount", aggregate.getTotalAmount(),
                "status", aggregate.getStatus().name(),
                "version", aggregate.getVersion()
        ));
    }

    /**
     * Get state at a specific version (temporal query).
     */
    @GetMapping("/orders/{orderId}/version/{version}")
    public ResponseEntity<Map<String, Object>> getStateAtVersion(
            @PathVariable String orderId,
            @PathVariable int version) {

        OrderAggregate aggregate = eventSourcingService.getOrderStateAtVersion(orderId, version);
        if (aggregate == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(Map.of(
                "orderId", aggregate.getOrderId(),
                "customerId", aggregate.getCustomerId(),
                "totalAmount", aggregate.getTotalAmount(),
                "status", aggregate.getStatus().name(),
                "version", aggregate.getVersion(),
                "note", "State reconstructed at version " + version
        ));
    }

    /**
     * Get complete event history for an order.
     */
    @GetMapping("/orders/{orderId}/history")
    public ResponseEntity<Map<String, Object>> getHistory(@PathVariable String orderId) {
        List<DomainEvent> events = eventSourcingService.getOrderHistory(orderId);
        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "totalEvents", events.size(),
                "events", events.stream().map(e -> Map.of(
                        "eventId", e.getEventId(),
                        "eventType", e.getEventType(),
                        "version", e.getVersion(),
                        "data", e.getData(),
                        "occurredAt", e.getOccurredAt().toString()
                )).toList()
        ));
    }
}
