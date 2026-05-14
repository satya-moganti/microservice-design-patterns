package com.ds.mdp.sidecar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * PATTERN: Sidecar
 *
 * The Sidecar pattern deploys helper components alongside the main service
 * to provide cross-cutting functionality without modifying the service itself.
 *
 * Common Sidecar Responsibilities:
 * - Logging and monitoring
 * - Configuration management
 * - Networking (service mesh proxy)
 * - Security (mTLS, auth)
 * - Health checking
 *
 * How it works:
 * - Sidecar runs as a separate process/container alongside the main service
 * - Shares the same lifecycle as the main service
 * - Intercepts or augments requests/responses
 * - Provides infrastructure concerns without polluting business logic
 *
 * In production: Envoy proxy, Istio service mesh, AWS App Mesh.
 *
 * This implementation demonstrates logging, metrics, and config sidecars.
 */
@Service
public class SidecarService {

    private static final Logger log = LoggerFactory.getLogger(SidecarService.class);

    private final LoggingSidecar loggingSidecar;
    private final MetricsSidecar metricsSidecar;
    private final ConfigSidecar configSidecar;

    public SidecarService() {
        this.loggingSidecar = new LoggingSidecar();
        this.metricsSidecar = new MetricsSidecar();
        this.configSidecar = new ConfigSidecar();
    }

    /**
     * Processes a request with sidecar support.
     */
    public Map<String, Object> processWithSidecars(String operation, Map<String, Object> payload) {
        // Pre-processing by sidecars
        loggingSidecar.logRequest(operation, payload);
        metricsSidecar.recordRequest(operation);

        // Check configuration
        Map<String, String> config = configSidecar.getConfig();

        // Main service logic
        Map<String, Object> result = new HashMap<>();
        result.put("operation", operation);
        result.put("processed", true);
        result.put("timestamp", LocalDateTime.now().toString());
        result.put("config", config);

        // Post-processing by sidecars
        loggingSidecar.logResponse(operation, result);
        metricsSidecar.recordResponse(operation, true);

        return result;
    }

    public LoggingSidecar getLoggingSidecar() { return loggingSidecar; }
    public MetricsSidecar getMetricsSidecar() { return metricsSidecar; }
    public ConfigSidecar getConfigSidecar() { return configSidecar; }

    // ==================== Logging Sidecar ====================

    /**
     * Logging Sidecar: Captures and stores structured logs.
     */
    public static class LoggingSidecar {
        private final Queue<Map<String, Object>> logEntries = new ConcurrentLinkedQueue<>();

        public void logRequest(String operation, Map<String, Object> payload) {
            logEntries.add(Map.of(
                    "type", "REQUEST",
                    "operation", operation,
                    "timestamp", LocalDateTime.now().toString(),
                    "payloadSize", payload.size()
            ));
        }

        public void logResponse(String operation, Map<String, Object> response) {
            logEntries.add(Map.of(
                    "type", "RESPONSE",
                    "operation", operation,
                    "timestamp", LocalDateTime.now().toString(),
                    "success", true
            ));
        }

        public List<Map<String, Object>> getLogs() {
            return List.copyOf(logEntries);
        }

        public void clearLogs() {
            logEntries.clear();
        }
    }

    // ==================== Metrics Sidecar ====================

    /**
     * Metrics Sidecar: Collects operational metrics.
     */
    public static class MetricsSidecar {
        private final Map<String, Integer> requestCounts = new HashMap<>();
        private final Map<String, Integer> successCounts = new HashMap<>();
        private final Map<String, Integer> failureCounts = new HashMap<>();

        public void recordRequest(String operation) {
            requestCounts.merge(operation, 1, Integer::sum);
        }

        public void recordResponse(String operation, boolean success) {
            if (success) {
                successCounts.merge(operation, 1, Integer::sum);
            } else {
                failureCounts.merge(operation, 1, Integer::sum);
            }
        }

        public Map<String, Object> getMetrics() {
            return Map.of(
                    "requestCounts", Map.copyOf(requestCounts),
                    "successCounts", Map.copyOf(successCounts),
                    "failureCounts", Map.copyOf(failureCounts)
            );
        }
    }

    // ==================== Config Sidecar ====================

    /**
     * Configuration Sidecar: Manages dynamic configuration.
     */
    public static class ConfigSidecar {
        private final Map<String, String> config = new HashMap<>(Map.of(
                "timeout", "30s",
                "retryCount", "3",
                "logLevel", "INFO",
                "featureFlag.newUI", "true"
        ));

        public Map<String, String> getConfig() {
            return Map.copyOf(config);
        }

        public void updateConfig(String key, String value) {
            config.put(key, value);
        }

        public String getConfigValue(String key) {
            return config.get(key);
        }
    }
}
