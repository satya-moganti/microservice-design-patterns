package com.ds.mdp.circuitbreaker;

import com.ds.mdp.common.model.Order;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Circuit Breaker pattern.
 */
@RestController
@RequestMapping("/api/circuit-breaker")
public class CircuitBreakerController {

    private final CircuitBreakerOrderService orderService;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public CircuitBreakerController(CircuitBreakerOrderService orderService,
                                     CircuitBreakerRegistry circuitBreakerRegistry) {
        this.orderService = orderService;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> placeOrder(@RequestBody Order order) {
        Order result = orderService.placeOrder(order);
        return ResponseEntity.ok(Map.of(
                "order", result,
                "circuitBreakerState", getCircuitBreakerState()
        ));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable String orderId) {
        Order result = orderService.getOrder(orderId);
        return ResponseEntity.ok(Map.of(
                "order", result != null ? result : "Not found",
                "circuitBreakerState", getCircuitBreakerState()
        ));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("orderService");
        return ResponseEntity.ok(Map.of(
                "state", cb.getState().name(),
                "failureRate", cb.getMetrics().getFailureRate(),
                "numberOfBufferedCalls", cb.getMetrics().getNumberOfBufferedCalls(),
                "numberOfFailedCalls", cb.getMetrics().getNumberOfFailedCalls(),
                "numberOfSuccessfulCalls", cb.getMetrics().getNumberOfSuccessfulCalls()
        ));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        orderService.resetCallCount();
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("orderService");
        cb.reset();
        return ResponseEntity.ok(Map.of("message", "Circuit breaker reset", "state", "CLOSED"));
    }

    private String getCircuitBreakerState() {
        return circuitBreakerRegistry.circuitBreaker("orderService").getState().name();
    }
}
