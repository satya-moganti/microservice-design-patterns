package com.ds.mdp.retry;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Retry pattern.
 */
@RestController
@RequestMapping("/api/retry")
public class RetryController {

    private final RetryService retryService;

    public RetryController(RetryService retryService) {
        this.retryService = retryService;
    }

    /**
     * Calls an external service with automatic retry.
     */
    @PostMapping("/call/{requestId}")
    public ResponseEntity<Map<String, Object>> callService(@PathVariable String requestId) {
        String result = retryService.callExternalService(requestId);
        return ResponseEntity.ok(Map.of(
                "result", result,
                "attemptLog", retryService.getAttemptLog()
        ));
    }

    /**
     * Configure the number of failures before success.
     */
    @PostMapping("/configure")
    public ResponseEntity<Map<String, String>> configure(@RequestParam int failUntilAttempt) {
        retryService.setFailUntilAttempt(failUntilAttempt);
        return ResponseEntity.ok(Map.of(
                "message", "Configured to fail first " + failUntilAttempt + " attempts",
                "maxRetries", "3 (configured in application.properties)"
        ));
    }

    /**
     * Reset the retry service state.
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        retryService.reset();
        return ResponseEntity.ok(Map.of("message", "Retry service reset"));
    }

    /**
     * Get the attempt log.
     */
    @GetMapping("/log")
    public ResponseEntity<Map<String, Object>> getLog() {
        return ResponseEntity.ok(Map.of("attemptLog", retryService.getAttemptLog()));
    }
}
