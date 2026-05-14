package com.ds.mdp.bulkhead;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Bulkhead pattern.
 */
@RestController
@RequestMapping("/api/bulkhead")
public class BulkheadController {

    private final BulkheadService bulkheadService;

    public BulkheadController(BulkheadService bulkheadService) {
        this.bulkheadService = bulkheadService;
    }

    /**
     * Process an order with bulkhead protection.
     */
    @PostMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> processOrder(@PathVariable String orderId) {
        String result = bulkheadService.processOrder(orderId);
        return ResponseEntity.ok(Map.of(
                "result", result,
                "metrics", bulkheadService.getMetrics()
        ));
    }

    /**
     * Get bulkhead metrics.
     */
    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        BulkheadService.BulkheadMetrics metrics = bulkheadService.getMetrics();
        return ResponseEntity.ok(Map.of(
                "currentConcurrentCalls", metrics.currentConcurrent(),
                "totalCalls", metrics.totalCalls(),
                "rejectedCalls", metrics.rejectedCalls(),
                "maxConcurrentCalls", 10
        ));
    }

    /**
     * Reset metrics.
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        bulkheadService.resetMetrics();
        return ResponseEntity.ok(Map.of("message", "Bulkhead metrics reset"));
    }
}
