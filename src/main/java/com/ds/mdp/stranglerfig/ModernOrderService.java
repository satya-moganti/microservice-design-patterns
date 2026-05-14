package com.ds.mdp.stranglerfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * The modern microservice replacement for the legacy system.
 * This represents the "new" system gradually taking over.
 */
@Service
public class ModernOrderService {

    private static final Logger log = LoggerFactory.getLogger(ModernOrderService.class);

    /**
     * Modern order creation - decoupled, fast, maintainable.
     */
    public Map<String, Object> createOrder(Map<String, Object> request) {
        log.info("MODERN: Processing order in new microservice");

        return Map.of(
                "source", "MODERN_MICROSERVICE",
                "orderId", UUID.randomUUID().toString(),
                "status", "CREATED",
                "message", "Processed by modern microservice",
                "features", "async, event-driven, scalable"
        );
    }

    /**
     * Modern order query.
     */
    public Map<String, Object> getOrder(String orderId) {
        log.info("MODERN: Querying order {} in new microservice", orderId);
        return Map.of(
                "source", "MODERN_MICROSERVICE",
                "orderId", orderId,
                "status", "CREATED",
                "message", "Retrieved from modern microservice"
        );
    }
}
