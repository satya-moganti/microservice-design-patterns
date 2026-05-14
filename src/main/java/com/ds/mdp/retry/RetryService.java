package com.ds.mdp.retry;

import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PATTERN: Retry
 *
 * The Retry pattern handles transient failures by automatically retrying
 * failed operations. It's useful when failures are temporary (network glitches,
 * service restarts, temporary overload).
 *
 * Configuration (see application.properties):
 * - maxAttempts: Maximum number of retry attempts
 * - waitDuration: Time between retries
 * - enableExponentialBackoff: Increases wait time between retries
 * - exponentialBackoffMultiplier: Factor to multiply wait time
 *
 * Best Practices:
 * - Only retry on transient failures (not business logic errors)
 * - Use exponential backoff to avoid overwhelming the service
 * - Set a maximum number of retries
 * - Make operations idempotent
 *
 * Usage: Annotate methods with @Retry for automatic retry behavior.
 */
@Service
public class RetryService {

    private static final Logger log = LoggerFactory.getLogger(RetryService.class);

    private final AtomicInteger attemptCounter = new AtomicInteger(0);
    private final List<String> attemptLog = new ArrayList<>();
    private int failUntilAttempt = 2; // Fail first N attempts

    /**
     * Simulates calling an external service that may fail transiently.
     * Resilience4j will automatically retry on failure.
     */
    @Retry(name = "orderService", fallbackMethod = "callExternalServiceFallback")
    public String callExternalService(String requestId) {
        int attempt = attemptCounter.incrementAndGet();
        String logEntry = String.format("Attempt %d at %s for request: %s",
                attempt, LocalDateTime.now(), requestId);
        attemptLog.add(logEntry);

        log.info("Retry Pattern: {} ", logEntry);

        if (attempt <= failUntilAttempt) {
            log.warn("Retry Pattern: Simulating transient failure (attempt {})", attempt);
            throw new RuntimeException("Transient failure - service temporarily unavailable");
        }

        log.info("Retry Pattern: Service call succeeded on attempt {}", attempt);
        return "Success on attempt " + attempt + " for request: " + requestId;
    }

    /**
     * Fallback method when all retries are exhausted.
     */
    public String callExternalServiceFallback(String requestId, Throwable throwable) {
        log.error("Retry Pattern: All retries exhausted for request: {}. Error: {}",
                requestId, throwable.getMessage());
        return "Fallback response for request: " + requestId +
                " (all retries exhausted: " + throwable.getMessage() + ")";
    }

    /**
     * Returns the attempt log for inspection.
     */
    public List<String> getAttemptLog() {
        return List.copyOf(attemptLog);
    }

    /**
     * Resets the counter and log.
     */
    public void reset() {
        attemptCounter.set(0);
        attemptLog.clear();
    }

    /**
     * Configure how many attempts should fail before succeeding.
     */
    public void setFailUntilAttempt(int failUntilAttempt) {
        this.failUntilAttempt = failUntilAttempt;
    }
}
