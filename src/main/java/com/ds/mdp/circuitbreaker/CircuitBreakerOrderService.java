package com.ds.mdp.circuitbreaker;

import com.ds.mdp.common.exception.ServiceException;
import com.ds.mdp.common.model.Order;
import com.ds.mdp.common.model.OrderStatus;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PATTERN: Circuit Breaker
 *
 * The Circuit Breaker pattern prevents cascading failures in distributed systems.
 * It wraps calls to external services and monitors for failures.
 *
 * States:
 * - CLOSED: Normal operation, requests pass through
 * - OPEN: Failures exceeded threshold, requests are rejected immediately
 * - HALF_OPEN: After timeout, allows limited requests to test recovery
 *
 * Configuration (see application.properties):
 * - slidingWindowSize: Number of calls to evaluate
 * - failureRateThreshold: Percentage of failures to trip the breaker
 * - waitDurationInOpenState: Time before transitioning to HALF_OPEN
 *
 * Usage: Annotate service methods with @CircuitBreaker to protect against
 * downstream service failures.
 */
@Service
public class CircuitBreakerOrderService {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerOrderService.class);

    private final Map<String, Order> orderStore = new ConcurrentHashMap<>();
    private final AtomicInteger callCount = new AtomicInteger(0);

    // Simulate intermittent failures (every 3rd call fails)
    private boolean shouldSimulateFailure() {
        return callCount.incrementAndGet() % 3 == 0;
    }

    /**
     * Places an order with circuit breaker protection.
     * If the downstream payment service is unavailable, the circuit breaker
     * will open and subsequent calls will be short-circuited to the fallback.
     */
    @CircuitBreaker(name = "orderService", fallbackMethod = "placeOrderFallback")
    public Order placeOrder(Order order) {
        log.info("Circuit Breaker: Attempting to place order: {}", order.getOrderId());

        if (shouldSimulateFailure()) {
            throw new ServiceException(
                    "Payment service unavailable",
                    "PAYMENT_SERVICE_DOWN",
                    "payment-service"
            );
        }

        order.setStatus(OrderStatus.PAYMENT_COMPLETED);
        orderStore.put(order.getOrderId(), order);
        log.info("Circuit Breaker: Order placed successfully: {}", order.getOrderId());
        return order;
    }

    /**
     * Fallback method invoked when the circuit breaker is OPEN.
     * Provides a degraded but functional response.
     */
    public Order placeOrderFallback(Order order, Throwable throwable) {
        log.warn("Circuit Breaker OPEN: Fallback triggered for order: {}. Reason: {}",
                order.getOrderId(), throwable.getMessage());

        order.setStatus(OrderStatus.PAYMENT_PENDING);
        orderStore.put(order.getOrderId(), order);

        // Queue for later processing
        log.info("Circuit Breaker: Order queued for retry: {}", order.getOrderId());
        return order;
    }

    /**
     * Retrieves an order by ID with circuit breaker protection.
     */
    @CircuitBreaker(name = "orderService", fallbackMethod = "getOrderFallback")
    public Order getOrder(String orderId) {
        log.info("Circuit Breaker: Fetching order: {}", orderId);

        if (shouldSimulateFailure()) {
            throw new ServiceException(
                    "Order service database unavailable",
                    "DB_UNAVAILABLE",
                    "order-service"
            );
        }

        return orderStore.get(orderId);
    }

    /**
     * Fallback for order retrieval - returns cached/stale data.
     */
    public Order getOrderFallback(String orderId, Throwable throwable) {
        log.warn("Circuit Breaker OPEN: Returning cached order for: {}. Reason: {}",
                orderId, throwable.getMessage());

        Order cachedOrder = orderStore.get(orderId);
        if (cachedOrder == null) {
            cachedOrder = new Order();
            cachedOrder.setOrderId(orderId);
            cachedOrder.setStatus(OrderStatus.CREATED);
        }
        return cachedOrder;
    }

    /**
     * Resets the call counter (for demo purposes).
     */
    public void resetCallCount() {
        callCount.set(0);
    }
}
