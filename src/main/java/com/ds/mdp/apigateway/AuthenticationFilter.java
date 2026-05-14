package com.ds.mdp.apigateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Authentication filter for the API Gateway.
 * Validates API keys before routing requests to downstream services.
 */
@Component
public class AuthenticationFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationFilter.class);

    // Simulated valid API keys (in production, use a secure store)
    private static final Set<String> VALID_API_KEYS = Set.of(
            "api-key-001",
            "api-key-002",
            "api-key-demo"
    );

    /**
     * Authenticates the request using the provided API key.
     *
     * @param apiKey the API key from the request header
     * @return true if authenticated, false otherwise
     */
    public boolean authenticate(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Authentication failed: No API key provided");
            return false;
        }

        boolean isValid = VALID_API_KEYS.contains(apiKey);
        if (!isValid) {
            log.warn("Authentication failed: Invalid API key");
        } else {
            log.debug("Authentication successful for API key: {}...", apiKey.substring(0, 5));
        }
        return isValid;
    }
}
