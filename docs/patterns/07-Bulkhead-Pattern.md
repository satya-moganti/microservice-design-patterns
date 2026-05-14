# Pattern 7: Bulkhead

## Overview

The Bulkhead pattern **isolates service calls into separate pools** so that if one service fails or becomes slow, it doesn't consume all available resources and affect other services. Named after ship hull compartments.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          BULKHEAD PATTERN ARCHITECTURE                            │
│                                                                                 │
│  Incoming Requests (15 concurrent)                                              │
│  ┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐┌───┐│
│  │ 1 ││ 2 ││ 3 ││ 4 ││ 5 ││ 6 ││ 7 ││ 8 ││ 9 ││10 ││11 ││12 ││13 ││14 ││15 ││
│  └─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘└─┬─┘│
│    │    │    │    │    │    │    │    │    │    │    │    │    │    │    │  │
│    └────┴────┴────┴────┴────┴────┴────┴────┴────┴────┼────┼────┼────┼────┘  │
│                         │                            │    │    │    │       │
│                         ▼                            ▼    ▼    ▼    ▼       │
│  ┌──────────────────────────────────────┐   ┌─────────────────────────┐    │
│  │     BULKHEAD (max 10 concurrent)     │   │    OVERFLOW (rejected)  │    │
│  │                                      │   │                         │    │
│  │  ┌────┐┌────┐┌────┐┌────┐┌────┐     │   │  Request 11: REJECTED   │    │
│  │  │Slot││Slot││Slot││Slot││Slot│     │   │  Request 12: REJECTED   │    │
│  │  │ 1  ││ 2  ││ 3  ││ 4  ││ 5  │     │   │  Request 13: REJECTED   │    │
│  │  └────┘└────┘└────┘└────┘└────┘     │   │  Request 14: REJECTED   │    │
│  │  ┌────┐┌────┐┌────┐┌────┐┌────┐     │   │  Request 15: REJECTED   │    │
│  │  │Slot││Slot││Slot││Slot││Slot│     │   │                         │    │
│  │  │ 6  ││ 7  ││ 8  ││ 9  ││ 10 │     │   │  Fallback Response:     │    │
│  │  └────┘└────┘└────┘└────┘└────┘     │   │  "Service at capacity"  │    │
│  │                                      │   └─────────────────────────┘    │
│  │  All 10 slots occupied              │                                   │
│  │  Processing time: ~2 seconds each    │                                   │
│  └──────────────────────────────────────┘                                   │
│                         │                                                    │
│                         ▼                                                    │
│                  ┌──────────────┐                                            │
│                  │Order Service │                                            │
│                  │ (processing) │                                            │
│                  └──────────────┘                                            │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram

```
processOrder("ORD-001"):
    │
    │  @Bulkhead(name="orderService", fallbackMethod="processOrderFallback")
    │
    ▼
Resilience4j Bulkhead Check:
    │
    ├── currentConcurrentCalls < maxConcurrentCalls (10)?
    │       │
    │       ├── YES: Acquire permit
    │       │       │
    │       │       ▼
    │       │   concurrentCalls.incrementAndGet()  → e.g., 7
    │       │   Thread.sleep(2000)  ← simulates processing
    │       │   concurrentCalls.decrementAndGet()  → 6
    │       │   return "Order ORD-001 processed (concurrent: 7)"
    │       │
    │       └── NO: Wait up to maxWaitDuration (10ms)
    │               │
    │               ├── Permit freed within 10ms? → Acquire and proceed
    │               │
    │               └── Timeout (no permit available)
    │                       │
    │                       ▼
    │               processOrderFallback("ORD-001", BulkheadFullException)
    │                       │
    │                       ▼
    │               rejectedCalls.incrementAndGet()
    │               return "Order ORD-001 rejected - service at capacity"
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Service | [`src/main/java/com/ds/mdp/bulkhead/BulkheadService.java`](../../src/main/java/com/ds/mdp/bulkhead/BulkheadService.java) | @Bulkhead annotated service |
| Controller | [`src/main/java/com/ds/mdp/bulkhead/BulkheadController.java`](../../src/main/java/com/ds/mdp/bulkhead/BulkheadController.java) | REST endpoints and metrics |
| Config | [`src/main/resources/application.properties`](../../src/main/resources/application.properties) | Bulkhead configuration |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/bulkhead/orders/{orderId}` | Process order (2s, bulkhead protected) |
| GET | `/api/bulkhead/metrics` | View current/total/rejected counts |
| POST | `/api/bulkhead/reset` | Reset metrics |

---

## Testing with cURL

```bash
# Single request (takes 2 seconds)
curl -X POST http://localhost:8080/api/bulkhead/orders/ORD-001

# Send many concurrent (some will be rejected)
for i in $(seq 1 15); do curl -X POST http://localhost:8080/api/bulkhead/orders/ORD-$i & done

# Check metrics
curl http://localhost:8080/api/bulkhead/metrics
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Failure isolation | One slow service doesn't exhaust all threads |
| Resource protection | Prevents thread pool exhaustion |
| Predictable capacity | Known limits per downstream service |
| Graceful degradation | Clear "at capacity" feedback |

---

## Related Patterns

- **Circuit Breaker** (Pattern 2) - Circuit breaker per call; bulkhead per resource pool
- **Retry** (Pattern 6) - Retries consume bulkhead slots
- **API Gateway** (Pattern 1) - Gateway can apply bulkheads per route
