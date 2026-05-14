package com.ds.mdp.stranglerfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Simulates the legacy monolithic order service.
 * This represents the "old" system being gradually replaced.
 */
@Service
public class LegacyOrderService {

    private static final Logger log = LoggerFactory.getLogger(LegacyOrderService.class);

    /**
     * Legacy order creation - tightly coupled, hard to maintain.
     */
    public Map<String, Object> createOrder(Map<String, Object> request) {
        log.info("LEGACY: Processing order in monolithic system");

        // Simulate legacy processing (slow, coupled)
        try {
            Thread.sleep(500); // Legacy is slow
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return Map.of(
                "source", "LEGACY_SYSTEM",
                "orderId", "LEGACY-" + System.currentTimeMillis(),
                "status", "CREATED",
                "message", "Processed by legacy monolithic system"
        );
    }

    /**
     * Legacy order query.
     */
    public Map<String, Object> getOrder(String orderId) {
        log.info("LEGACY: Querying order {} in monolithic system", orderId);
        return Map.of(
                "source", "LEGACY_SYSTEM",
                "orderId", orderId,
                "status", "UNKNOWN",
                "message", "Retrieved from legacy system"
        );
    }
}
