package com.ds.mdp.cqrs.query;

import com.ds.mdp.common.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * PATTERN: CQRS - Query Side
 *
 * The Query Handler processes read operations from a denormalized read model.
 * The read model is optimized for queries and updated asynchronously via events.
 *
 * Advantages of separate read model:
 * - Optimized for specific query patterns
 * - Can use different storage (e.g., Elasticsearch, Redis)
 * - Scales independently from write operations
 * - Can have multiple read models for different views
 */
@Service
public class QueryHandler {

    private static final Logger log = LoggerFactory.getLogger(QueryHandler.class);

    // Read model - denormalized for fast queries
    private final Map<String, OrderReadModel> readStore = new ConcurrentHashMap<>();

    /**
     * Query: Get order by ID from the read model.
     */
    public OrderReadModel getOrderById(String orderId) {
        log.debug("CQRS Query: Fetching order: {}", orderId);
        return readStore.get(orderId);
    }

    /**
     * Query: Get all orders for a customer.
     */
    public List<OrderReadModel> getOrdersByCustomer(String customerId) {
        log.debug("CQRS Query: Fetching orders for customer: {}", customerId);
        return readStore.values().stream()
                .filter(order -> customerId.equals(order.getCustomerId()))
                .collect(Collectors.toList());
    }

    /**
     * Query: Get all orders with a specific status.
     */
    public List<OrderReadModel> getOrdersByStatus(OrderStatus status) {
        log.debug("CQRS Query: Fetching orders with status: {}", status);
        return readStore.values().stream()
                .filter(order -> status.equals(order.getStatus()))
                .collect(Collectors.toList());
    }

    /**
     * Query: Get all orders.
     */
    public List<OrderReadModel> getAllOrders() {
        log.debug("CQRS Query: Fetching all orders");
        return List.copyOf(readStore.values());
    }

    /**
     * Updates the read model (called by event handlers).
     */
    public void updateReadModel(OrderReadModel model) {
        readStore.put(model.getOrderId(), model);
        log.debug("CQRS Query: Read model updated for order: {}", model.getOrderId());
    }
}
