package com.ds.mdp.stranglerfig;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Strangler Fig pattern.
 */
@RestController
@RequestMapping("/api/strangler-fig")
public class StranglerFigController {

    private final StranglerFigRouter router;

    public StranglerFigController(StranglerFigRouter router) {
        this.router = router;
    }

    /**
     * Create order - routed based on migration status.
     */
    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Map<String, Object> request) {
        Map<String, Object> result = router.route("createOrder", request);
        return ResponseEntity.ok(result);
    }

    /**
     * Get order - routed based on migration status.
     */
    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable String orderId) {
        Map<String, Object> result = router.route("getOrder", Map.of("orderId", orderId));
        return ResponseEntity.ok(result);
    }

    /**
     * Migrate a feature to the modern service.
     */
    @PostMapping("/migrate/{feature}")
    public ResponseEntity<Map<String, Object>> migrateFeature(@PathVariable String feature) {
        router.migrateFeature(feature);
        return ResponseEntity.ok(Map.of(
                "message", "Feature '" + feature + "' migrated to modern service",
                "migrationStatus", router.getMigrationStatus()
        ));
    }

    /**
     * Rollback a feature to the legacy service.
     */
    @PostMapping("/rollback/{feature}")
    public ResponseEntity<Map<String, Object>> rollbackFeature(@PathVariable String feature) {
        router.rollbackFeature(feature);
        return ResponseEntity.ok(Map.of(
                "message", "Feature '" + feature + "' rolled back to legacy service",
                "migrationStatus", router.getMigrationStatus()
        ));
    }

    /**
     * Get current migration status.
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getMigrationStatus() {
        return ResponseEntity.ok(router.getMigrationStatus());
    }
}
