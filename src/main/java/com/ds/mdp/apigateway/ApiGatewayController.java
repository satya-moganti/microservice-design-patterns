package com.ds.mdp.apigateway;

import com.ds.mdp.common.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * PATTERN: API Gateway
 *
 * The API Gateway pattern provides a single entry point for all client requests.
 * It acts as a reverse proxy, routing requests to the appropriate microservice.
 *
 * Responsibilities:
 * - Request routing
 * - Authentication & Authorization
 * - Rate limiting
 * - Request/Response transformation
 * - Load balancing
 * - Caching
 * - Logging & Monitoring
 *
 * Usage: All external clients communicate through this gateway instead of
 * directly calling individual microservices.
 */
@RestController
@RequestMapping("/api/gateway")
public class ApiGatewayController {

    private static final Logger log = LoggerFactory.getLogger(ApiGatewayController.class);

    private final RequestRouter requestRouter;
    private final AuthenticationFilter authenticationFilter;
    private final RateLimiterFilter rateLimiterFilter;

    public ApiGatewayController(RequestRouter requestRouter,
                                 AuthenticationFilter authenticationFilter,
                                 RateLimiterFilter rateLimiterFilter) {
        this.requestRouter = requestRouter;
        this.authenticationFilter = authenticationFilter;
        this.rateLimiterFilter = rateLimiterFilter;
    }

    /**
     * Routes order-related requests through the gateway.
     */
    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody Order order) {

        log.info("API Gateway: Received order creation request for customer: {}", order.getCustomerId());

        // Step 1: Authentication
        if (!authenticationFilter.authenticate(apiKey)) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Unauthorized", "message", "Invalid API key"));
        }

        // Step 2: Rate Limiting
        if (!rateLimiterFilter.allowRequest(apiKey)) {
            return ResponseEntity.status(429)
                    .body(Map.of("error", "Too Many Requests", "message", "Rate limit exceeded"));
        }

        // Step 3: Route to appropriate service
        Map<String, Object> response = requestRouter.routeOrderRequest(order);

        log.info("API Gateway: Order processed successfully");
        return ResponseEntity.ok(response);
    }

    /**
     * Routes order query requests through the gateway.
     */
    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @PathVariable String orderId) {

        log.info("API Gateway: Received order query for orderId: {}", orderId);

        if (!authenticationFilter.authenticate(apiKey)) {
            return ResponseEntity.status(401)
                    .body(Map.of("error", "Unauthorized", "message", "Invalid API key"));
        }

        Map<String, Object> response = requestRouter.routeOrderQuery(orderId);
        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint for the gateway.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "gateway", "active",
                "services", requestRouter.getServiceHealth()
        ));
    }
}
