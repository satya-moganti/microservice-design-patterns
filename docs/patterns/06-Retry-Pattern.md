# Pattern 6: Retry

## Overview

The Retry pattern automatically **retries failed operations** that may succeed on subsequent attempts, handling transient failures like network glitches or temporary service unavailability.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                            RETRY PATTERN ARCHITECTURE                             │
│                                                                                 │
│  ┌──────────┐     ┌──────────────────────────────────────────┐     ┌─────────┐ │
│  │          │     │         RESILIENCE4J RETRY WRAPPER        │     │External │ │
│  │  Client  │────▶│                                          │────▶│ Service │ │
│  │          │     │  Configuration:                          │     │         │ │
│  │          │◀────│    maxAttempts: 3                         │◀────│         │ │
│  │          │     │    waitDuration: 1s                       │     │         │ │
│  └──────────┘     │    exponentialBackoff: true               │     └─────────┘ │
│                   │    multiplier: 2                          │                  │
│                   │                                          │                  │
│                   │  ┌────────────────────────────────────┐  │                  │
│                   │  │ Attempt Timeline:                  │  │                  │
│                   │  │                                    │  │                  │
│                   │  │ t=0s   Attempt 1 ──── FAIL         │  │                  │
│                   │  │        wait 1s                     │  │                  │
│                   │  │ t=1s   Attempt 2 ──── FAIL         │  │                  │
│                   │  │        wait 2s (1s * 2)            │  │                  │
│                   │  │ t=3s   Attempt 3 ──── SUCCESS      │  │                  │
│                   │  │        return result               │  │                  │
│                   │  │                                    │  │                  │
│                   │  │ OR if Attempt 3 also fails:        │  │                  │
│                   │  │ t=3s   Attempt 3 ──── FAIL         │  │                  │
│                   │  │        → FALLBACK METHOD            │  │                  │
│                   │  └────────────────────────────────────┘  │                  │
│                   └──────────────────────────────────────────┘                  │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram

```
callExternalService("REQ-001")
    │
    │  @Retry(name="orderService", fallbackMethod="callExternalServiceFallback")
    │
    ▼
┌─────────────────────────────────────────────────────────────┐
│ ATTEMPT 1 (t=0s)                                            │
│   attemptCounter++ → 1                                      │
│   attemptLog.add("Attempt 1 at 2024-01-01T10:00:00")       │
│   failUntilAttempt=2, so 1 <= 2 → THROW RuntimeException   │
└─────────────────────────────────────────────────────────────┘
    │
    │  Resilience4j catches exception
    │  Wait: 1 second (initialWait * 2^0)
    │
    ▼
┌─────────────────────────────────────────────────────────────┐
│ ATTEMPT 2 (t=1s)                                            │
│   attemptCounter++ → 2                                      │
│   attemptLog.add("Attempt 2 at 2024-01-01T10:00:01")       │
│   failUntilAttempt=2, so 2 <= 2 → THROW RuntimeException   │
└─────────────────────────────────────────────────────────────┘
    │
    │  Resilience4j catches exception
    │  Wait: 2 seconds (1s * 2^1)
    │
    ▼
┌─────────────────────────────────────────────────────────────┐
│ ATTEMPT 3 (t=3s)                                            │
│   attemptCounter++ → 3                                      │
│   attemptLog.add("Attempt 3 at 2024-01-01T10:00:03")       │
│   failUntilAttempt=2, so 3 > 2 → SUCCESS                   │
│   return "Success on attempt 3 for request: REQ-001"        │
└─────────────────────────────────────────────────────────────┘
    │
    ▼
Response to client: {result: "Success on attempt 3", attemptLog: [...]}
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Service | [`src/main/java/com/ds/mdp/retry/RetryService.java`](../../src/main/java/com/ds/mdp/retry/RetryService.java) | @Retry annotated service with failure simulation |
| Controller | [`src/main/java/com/ds/mdp/retry/RetryController.java`](../../src/main/java/com/ds/mdp/retry/RetryController.java) | REST endpoints |
| Config | [`src/main/resources/application.properties`](../../src/main/resources/application.properties) | Retry configuration |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/retry/call/{requestId}` | Call service with automatic retry |
| POST | `/api/retry/configure?failUntilAttempt=N` | Set how many attempts fail |
| POST | `/api/retry/reset` | Reset counter and log |
| GET | `/api/retry/log` | View all attempt details |

---

## Testing with cURL

```bash
# Default: fails 2 times, succeeds on 3rd
curl -X POST http://localhost:8080/api/retry/call/REQ-001

# View attempt log
curl http://localhost:8080/api/retry/log

# Reset, then configure to fail 4 times (exceeds max → fallback)
curl -X POST http://localhost:8080/api/retry/reset
curl -X POST "http://localhost:8080/api/retry/configure?failUntilAttempt=4"
curl -X POST http://localhost:8080/api/retry/call/REQ-002

# Reset, configure to never fail
curl -X POST http://localhost:8080/api/retry/reset
curl -X POST "http://localhost:8080/api/retry/configure?failUntilAttempt=0"
curl -X POST http://localhost:8080/api/retry/call/REQ-003
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Handles transient failures | Automatic recovery from temporary issues |
| Exponential backoff | Avoids overwhelming recovering services |
| Configurable | Tune attempts, delays, and backoff |
| Transparent | Callers don't need retry logic |
| Fallback | Graceful degradation when all retries fail |

---

## Related Patterns

- **Circuit Breaker** (Pattern 2) - Don't retry when circuit is OPEN
- **Bulkhead** (Pattern 7) - Retry within bulkhead limits
- **Saga** (Pattern 3) - Retry individual saga steps before compensating
