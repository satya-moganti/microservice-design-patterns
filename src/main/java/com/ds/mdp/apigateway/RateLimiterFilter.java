package com.ds.mdp.apigateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rate Limiter filter for the API Gateway.
 * Implements a sliding window rate limiting algorithm.
 */
@Component
public class RateLimiterFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterFilter.class);
    private static final int MAX_REQUESTS_PER_MINUTE = 60;
    private static final long WINDOW_SIZE_MS = 60_000;

    private final Map<String, RateLimitBucket> buckets = new ConcurrentHashMap<>();

    /**
     * Checks if the request is within the rate limit.
     *
     * @param apiKey the API key identifying the client
     * @return true if the request is allowed, false if rate limited
     */
    public boolean allowRequest(String apiKey) {
        if (apiKey == null) {
            return false;
        }

        RateLimitBucket bucket = buckets.computeIfAbsent(apiKey, k -> new RateLimitBucket());
        boolean allowed = bucket.tryConsume();

        if (!allowed) {
            log.warn("Rate limit exceeded for API key: {}...", apiKey.substring(0, 5));
        }
        return allowed;
    }

    /**
     * Inner class representing a rate limit bucket for a single client.
     */
    private static class RateLimitBucket {
        private final AtomicInteger requestCount = new AtomicInteger(0);
        private volatile long windowStart = Instant.now().toEpochMilli();

        boolean tryConsume() {
            long now = Instant.now().toEpochMilli();

            // Reset window if expired
            if (now - windowStart > WINDOW_SIZE_MS) {
                requestCount.set(0);
                windowStart = now;
            }

            return requestCount.incrementAndGet() <= MAX_REQUESTS_PER_MINUTE;
        }
    }
}
