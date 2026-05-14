package com.ds.mdp.stranglerfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PATTERN: Strangler Fig
 *
 * The Strangler Fig pattern enables incremental migration from a legacy monolithic
 * system to a new microservice architecture. Named after the strangler fig tree
 * that grows around a host tree and eventually replaces it.
 *
 * How it works:
 * 1. Place a facade/proxy in front of the legacy system
 * 2. Gradually route specific functionality to new microservices
 * 3. As features are migrated, more traffic goes to the new system
 * 4. Eventually, the legacy system is completely replaced
 *
 * Advantages:
 * - Zero-downtime migration
 * - Incremental risk reduction
 * - Easy rollback per feature
 * - Parallel running for validation
 *
 * Usage: Configure which features route to modern vs legacy services.
 */
@Component
public class StranglerFigRouter {

    private static final Logger log = LoggerFactory.getLogger(StranglerFigRouter.class);

    private final LegacyOrderService legacyService;
    private final ModernOrderService modernService;

    // Features that have been migrated to the modern service
    private final Set<String> migratedFeatures = ConcurrentHashMap.newKeySet();

    public StranglerFigRouter(LegacyOrderService legacyService, ModernOrderService modernService) {
        this.legacyService = legacyService;
        this.modernService = modernService;

        // Initially, some features are already migrated
        migratedFeatures.add("createOrder");
    }

    /**
     * Routes the request to either legacy or modern service based on migration status.
     */
    public Map<String, Object> route(String feature, Map<String, Object> request) {
        if (migratedFeatures.contains(feature)) {
            log.info("Strangler Fig: Routing '{}' to MODERN service", feature);
            return routeToModern(feature, request);
        } else {
            log.info("Strangler Fig: Routing '{}' to LEGACY service", feature);
            return routeToLegacy(feature, request);
        }
    }

    private Map<String, Object> routeToModern(String feature, Map<String, Object> request) {
        return switch (feature) {
            case "createOrder" -> modernService.createOrder(request);
            case "getOrder" -> modernService.getOrder((String) request.get("orderId"));
            default -> legacyService.createOrder(request);
        };
    }

    private Map<String, Object> routeToLegacy(String feature, Map<String, Object> request) {
        return switch (feature) {
            case "createOrder" -> legacyService.createOrder(request);
            case "getOrder" -> legacyService.getOrder((String) request.get("orderId"));
            default -> legacyService.createOrder(request);
        };
    }

    /**
     * Migrates a feature from legacy to modern service.
     */
    public void migrateFeature(String feature) {
        migratedFeatures.add(feature);
        log.info("Strangler Fig: Feature '{}' migrated to modern service", feature);
    }

    /**
     * Rolls back a feature to legacy service.
     */
    public void rollbackFeature(String feature) {
        migratedFeatures.remove(feature);
        log.info("Strangler Fig: Feature '{}' rolled back to legacy service", feature);
    }

    /**
     * Returns the current migration status.
     */
    public Map<String, Object> getMigrationStatus() {
        return Map.of(
                "migratedFeatures", Set.copyOf(migratedFeatures),
                "totalFeatures", 2,
                "migratedCount", migratedFeatures.size(),
                "migrationProgress", (migratedFeatures.size() * 100) / 2 + "%"
        );
    }
}
