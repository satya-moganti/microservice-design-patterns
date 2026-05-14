package com.ds.mdp.sidecar;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Sidecar pattern.
 */
@RestController
@RequestMapping("/api/sidecar")
public class SidecarController {

    private final SidecarService sidecarService;

    public SidecarController(SidecarService sidecarService) {
        this.sidecarService = sidecarService;
    }

    /**
     * Process a request with all sidecars active.
     */
    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> process(@RequestBody Map<String, Object> payload) {
        String operation = (String) payload.getOrDefault("operation", "default");
        Map<String, Object> result = sidecarService.processWithSidecars(operation, payload);
        return ResponseEntity.ok(result);
    }

    /**
     * Get logs from the logging sidecar.
     */
    @GetMapping("/logs")
    public ResponseEntity<Map<String, Object>> getLogs() {
        return ResponseEntity.ok(Map.of(
                "logs", sidecarService.getLoggingSidecar().getLogs()
        ));
    }

    /**
     * Get metrics from the metrics sidecar.
     */
    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        return ResponseEntity.ok(sidecarService.getMetricsSidecar().getMetrics());
    }

    /**
     * Get/update configuration from the config sidecar.
     */
    @GetMapping("/config")
    public ResponseEntity<Map<String, String>> getConfig() {
        return ResponseEntity.ok(sidecarService.getConfigSidecar().getConfig());
    }

    @PutMapping("/config")
    public ResponseEntity<Map<String, Object>> updateConfig(@RequestBody Map<String, String> updates) {
        updates.forEach((key, value) ->
                sidecarService.getConfigSidecar().updateConfig(key, value));
        return ResponseEntity.ok(Map.of(
                "message", "Configuration updated",
                "config", sidecarService.getConfigSidecar().getConfig()
        ));
    }
}
