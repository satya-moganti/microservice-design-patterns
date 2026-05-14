package com.ds.mdp.apigateway.downstream;

import com.ds.mdp.common.model.Order;
import com.ds.mdp.common.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Downstream Order Service.
 * In production, this would be a separate microservice accessed via HTTP/gRPC.
 * Here it simulates the downstream order management service that the API Gateway routes to.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final Map<String, Order> orderStore = new ConcurrentHashMap<>();

    /**
     * Creates a new order.
     */
    public Order createOrder(Order order) {
        log.info("[OrderService] Creating order: {} for customer: {}",
                order.getOrderId(), order.getCustomerId());

        order.setStatus(OrderStatus.CREATED);
        orderStore.put(order.getOrderId(), order);

        log.info("[OrderService] Order created successfully: {}", order.getOrderId());
        return order;
    }

    /**
     * Retrieves an order by ID.
     */
    public Optional<Order> getOrderById(String orderId) {
        log.info("[OrderService] Fetching order: {}", orderId);
        return Optional.ofNullable(orderStore.get(orderId));
    }

    /**
     * Retrieves all orders for a customer.
     */
    public List<Order> getOrdersByCustomer(String customerId) {
        log.info("[OrderService] Fetching orders for customer: {}", customerId);
        return orderStore.values().stream()
                .filter(order -> customerId.equals(order.getCustomerId()))
                .collect(Collectors.toList());
    }

    /**
     * Updates order status.
     */
    public Optional<Order> updateOrderStatus(String orderId, OrderStatus newStatus) {
        log.info("[OrderService] Updating order {} to status: {}", orderId, newStatus);
        Order order = orderStore.get(orderId);
        if (order != null) {
            order.setStatus(newStatus);
            return Optional.of(order);
        }
        return Optional.empty();
    }

    /**
     * Cancels an order.
     */
    public Optional<Order> cancelOrder(String orderId) {
        log.info("[OrderService] Cancelling order: {}", orderId);
        return updateOrderStatus(orderId, OrderStatus.CANCELLED);
    }

    /**
     * Returns total order count (for health/metrics).
     */
    public int getOrderCount() {
        return orderStore.size();
    }
}
