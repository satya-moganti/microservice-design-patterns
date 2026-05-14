package com.ds.mdp;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Index controller providing an overview of all implemented patterns and their endpoints.
 */
@RestController
public class IndexController {

    @GetMapping("/")
    public ResponseEntity<Map<String, Object>> index() {
        return ResponseEntity.ok(Map.of(
                "application", "Microservice Design Patterns",
                "version", "1.0.0",
                "description", "Comprehensive implementation of microservice design patterns using Spring Boot",
                "patterns", getPatternsList()
        ));
    }

    @GetMapping("/api/patterns")
    public ResponseEntity<List<Map<String, Object>>> getPatterns() {
        return ResponseEntity.ok(getPatternsList());
    }

    private List<Map<String, Object>> getPatternsList() {
        return List.of(
                Map.of(
                        "name", "API Gateway",
                        "endpoint", "/api/gateway/**",
                        "description", "Single entry point for all client requests with auth, rate limiting, and routing"
                ),
                Map.of(
                        "name", "Circuit Breaker",
                        "endpoint", "/api/circuit-breaker/**",
                        "description", "Prevents cascading failures with automatic fallback when services are unavailable"
                ),
                Map.of(
                        "name", "Saga (Orchestration)",
                        "endpoint", "/api/saga/**",
                        "description", "Manages distributed transactions with compensating actions for rollback"
                ),
                Map.of(
                        "name", "CQRS",
                        "endpoint", "/api/cqrs/**",
                        "description", "Separates read and write operations for independent scaling and optimization"
                ),
                Map.of(
                        "name", "Event Sourcing",
                        "endpoint", "/api/event-sourcing/**",
                        "description", "Stores state as a sequence of events with temporal query support"
                ),
                Map.of(
                        "name", "Retry",
                        "endpoint", "/api/retry/**",
                        "description", "Automatically retries failed operations with exponential backoff"
                ),
                Map.of(
                        "name", "Bulkhead",
                        "endpoint", "/api/bulkhead/**",
                        "description", "Isolates service calls to prevent resource exhaustion"
                ),
                Map.of(
                        "name", "Service Registry",
                        "endpoint", "/api/service-registry/**",
                        "description", "Service registration, discovery, and load balancing"
                ),
                Map.of(
                        "name", "Strangler Fig",
                        "endpoint", "/api/strangler-fig/**",
                        "description", "Incremental migration from legacy to modern microservices"
                ),
                Map.of(
                        "name", "Sidecar",
                        "endpoint", "/api/sidecar/**",
                        "description", "Cross-cutting concerns (logging, metrics, config) as companion services"
                )
        );
    }
}
