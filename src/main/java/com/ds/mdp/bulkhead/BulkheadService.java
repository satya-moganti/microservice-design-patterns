package com.ds.mdp.bulkhead;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * PATTERN: Bulkhead
 *
 * The Bulkhead pattern isolates elements of an application into pools so that
 * if one fails, the others will continue to function. Named after the
 * compartments (bulkheads) in a ship's hull.
 *
 * Types:
 * 1. Semaphore Bulkhead: Limits concurrent calls (implemented here)
 * 2. Thread Pool Bulkhead: Uses separate thread pools for isolation
 *
 * Configuration (see application.properties):
 * - maxConcurrentCalls: Maximum number of concurrent calls allowed
 * - maxWaitDuration: Maximum time to wait for permission
 *
 * How it works:
 * - Each service/resource gets its own "compartment" with limited capacity
 * - If one compartment is full, it doesn't affect others
 * - Prevents a slow/failing service from consuming all resources
 *
 * Usage: Annotate methods with @Bulkhead to limit concurrent access.
 */
@Service
public class BulkheadService {

    private static final Logger log = LoggerFactory.getLogger(BulkheadService.class);

    private final AtomicInteger concurrentCalls = new AtomicInteger(0);
    private final AtomicInteger totalCalls = new AtomicInteger(0);
    private final AtomicInteger rejectedCalls = new AtomicInteger(0);

    /**
     * Order processing with bulkhead protection.
     * Only allows a limited number of concurrent calls.
     */
    @Bulkhead(name = "orderService", fallbackMethod = "processOrderFallback")
    public String processOrder(String orderId) {
        int current = concurrentCalls.incrementAndGet();
        totalCalls.incrementAndGet();

        try {
            log.info("Bulkhead: Processing order {}. Concurrent calls: {}", orderId, current);

            // Simulate processing time
            Thread.sleep(2000);

            log.info("Bulkhead: Order {} processed successfully", orderId);
            return "Order " + orderId + " processed (concurrent: " + current + ")";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Order " + orderId + " interrupted";
        } finally {
            concurrentCalls.decrementAndGet();
        }
    }

    /**
     * Fallback when bulkhead is full (max concurrent calls reached).
     */
    public String processOrderFallback(String orderId, Throwable throwable) {
        rejectedCalls.incrementAndGet();
        log.warn("Bulkhead FULL: Order {} rejected. Reason: {}", orderId, throwable.getMessage());
        return "Order " + orderId + " rejected - service at capacity. Please retry later.";
    }

    /**
     * Returns bulkhead metrics.
     */
    public BulkheadMetrics getMetrics() {
        return new BulkheadMetrics(
                concurrentCalls.get(),
                totalCalls.get(),
                rejectedCalls.get()
        );
    }

    /**
     * Resets metrics.
     */
    public void resetMetrics() {
        totalCalls.set(0);
        rejectedCalls.set(0);
    }

    /**
     * Metrics record for the bulkhead.
     */
    public record BulkheadMetrics(int currentConcurrent, int totalCalls, int rejectedCalls) {}
}
