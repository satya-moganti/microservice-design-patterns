# Pattern 2: Circuit Breaker

## Overview

The Circuit Breaker pattern prevents **cascading failures** in distributed systems by monitoring calls to external services and short-circuiting requests when failures exceed a threshold.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         CIRCUIT BREAKER ARCHITECTURE                              │
│                                                                                 │
│  ┌──────────────┐     ┌──────────────────────────────────────┐     ┌─────────┐ │
│  │              │     │         CIRCUIT BREAKER               │     │         │ │
│  │   Calling    │     │                                      │     │ Payment │ │
│  │   Service    │────▶│  ┌────────────────────────────────┐  │────▶│ Service │ │
│  │   (Order)    │     │  │ Sliding Window (10 calls)      │  │     │         │ │
│  │              │◀────│  │                                │  │◀────│         │ │
│  │              │     │  │ [S][S][F][S][F][S][S][F][S][F] │  │     │         │ │
│  └──────────────┘     │  │                                │  │     └─────────┘ │
│                       │  │ Failure Rate: 40% (4/10)       │  │                  │
│                       │  │ Threshold: 50%                 │  │                  │
│                       │  └────────────────────────────────┘  │                  │
│                       │                                      │                  │
│                       │  State: CLOSED (below threshold)     │                  │
│                       └──────────────────────────────────────┘                  │
│                                                                                 │
│  When failure rate >= 50%:                                                      │
│                                                                                 │
│  ┌──────────────┐     ┌──────────────────────────────────────┐                  │
│  │              │     │         CIRCUIT BREAKER               │                  │
│  │   Calling    │     │                                      │     ╳ No call    │
│  │   Service    │────▶│  State: OPEN                         │     ╳ made to   │
│  │   (Order)    │     │                                      │     ╳ Payment   │
│  │              │◀────│  → Immediate FALLBACK response       │     ╳ Service   │
│  │              │     │  → "Payment pending, queued"         │                  │
│  └──────────────┘     └──────────────────────────────────────┘                  │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

---

## State Machine Diagram

```
                         ┌─────────────────────────────────────────┐
                         │                                         │
                         │  All requests pass through              │
                         │  Monitoring failure rate                │
                         │                                         │
                         ▼                                         │
                  ┌─────────────┐                                  │
          ┌──────│   CLOSED    │──────┐                           │
          │      └─────────────┘      │                           │
          │             │             │                           │
          │ Success     │ Failure     │ Success                   │
          │ (stays      │ rate >=50%  │ (stays                    │
          │  closed)    │             │  closed)                   │
          │             ▼             │                           │
          │      ┌─────────────┐      │                           │
          │      │    OPEN     │      │                           │
          │      └─────────────┘      │                           │
          │             │             │                           │
          │             │ After 5s    │                           │
          │             │ timeout     │                           │
          │             ▼             │                           │
          │      ┌─────────────┐      │                           │
          │      │  HALF_OPEN  │──────┘                           │
          │      └─────────────┘                                  │
          │             │                                         │
          │             │ Test calls fail                          │
          │             │                                         │
          │             ▼                                         │
          │      ┌─────────────┐                                  │
          └──────│    OPEN     │──────────────────────────────────┘
                 └─────────────┘       (cycle continues)


State Details:
┌─────────────┬────────────────────────────────────────────────────────┐
│ State       │ Behavior                                               │
├─────────────┼────────────────────────────────────────────────────────┤
│ CLOSED      │ Normal operation. All calls pass through.              │
│             │ Failures counted in sliding window.                    │
│             │ Transitions to OPEN when failure rate >= 50%.          │
├─────────────┼────────────────────────────────────────────────────────┤
│ OPEN        │ Fail-fast mode. NO calls reach downstream service.     │
│             │ Fallback method invoked immediately.                   │
│             │ Transitions to HALF_OPEN after 5 second wait.          │
├─────────────┼────────────────────────────────────────────────────────┤
│ HALF_OPEN   │ Testing mode. Allows 3 test calls through.            │
│             │ If test calls succeed → CLOSED (recovered).            │
│             │ If test calls fail → OPEN (still broken).              │
└─────────────┴────────────────────────────────────────────────────────┘
```

---

## Request Flow - Success vs Failure

```
SUCCESS PATH (Circuit CLOSED):
    Client → CircuitBreaker → placeOrder() → Payment OK → Return Order (PAYMENT_COMPLETED)

FAILURE PATH (Circuit trips to OPEN):
    Client → CircuitBreaker → placeOrder() → Payment FAILS
    Client → CircuitBreaker → placeOrder() → Payment FAILS
    Client → CircuitBreaker → placeOrder() → Payment FAILS
    ... (failure rate exceeds 50%)
    Client → CircuitBreaker → OPEN → placeOrderFallback() → Return Order (PAYMENT_PENDING)
    Client → CircuitBreaker → OPEN → placeOrderFallback() → Return Order (PAYMENT_PENDING)
    ... (all calls short-circuited for 5 seconds)

RECOVERY PATH (Circuit HALF_OPEN → CLOSED):
    ... (5 seconds pass)
    Client → CircuitBreaker → HALF_OPEN → placeOrder() → Payment OK → CLOSED
```

---

## Problem It Solves

When a downstream service is failing:
- Requests pile up waiting for timeouts (thread exhaustion)
- The calling service becomes unresponsive
- Failure cascades to upstream services
- Users experience long wait times instead of fast failures

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Service | [`src/main/java/com/ds/mdp/circuitbreaker/CircuitBreakerOrderService.java`](../../src/main/java/com/ds/mdp/circuitbreaker/CircuitBreakerOrderService.java) | Business logic with @CircuitBreaker annotations |
| Controller | [`src/main/java/com/ds/mdp/circuitbreaker/CircuitBreakerController.java`](../../src/main/java/com/ds/mdp/circuitbreaker/CircuitBreakerController.java) | REST endpoints and status monitoring |
| Config | [`src/main/resources/application.properties`](../../src/main/resources/application.properties) | Resilience4j configuration |

---

## Detailed Component Behavior

### CircuitBreakerOrderService - Key Methods

```
placeOrder(Order order):
    │
    ├── @CircuitBreaker(name="orderService", fallbackMethod="placeOrderFallback")
    │
    ├── Increment callCount (AtomicInteger)
    │
    ├── callCount % 3 == 0?  (simulates every 3rd call failing)
    │       ├── YES → throw ServiceException("Payment service unavailable")
    │       │         (Circuit breaker records this as a FAILURE)
    │       │
    │       └── NO  → order.setStatus(PAYMENT_COMPLETED)
    │                 orderStore.put(orderId, order)
    │                 return order
    │                 (Circuit breaker records this as a SUCCESS)
    │
    └── If circuit is OPEN → placeOrderFallback() called directly
            │
            └── order.setStatus(PAYMENT_PENDING)
                orderStore.put(orderId, order)
                log "Order queued for retry"
                return order (degraded response)
```

### Configuration Explained

```properties
# How many calls to evaluate (sliding window)
resilience4j.circuitbreaker.instances.orderService.slidingWindowSize=10

# Minimum calls before breaker can trip
resilience4j.circuitbreaker.instances.orderService.minimumNumberOfCalls=5

# Failure percentage to trip the breaker
resilience4j.circuitbreaker.instances.orderService.failureRateThreshold=50

# How long to stay OPEN before testing
resilience4j.circuitbreaker.instances.orderService.waitDurationInOpenState=5s

# How many test calls in HALF_OPEN
resilience4j.circuitbreaker.instances.orderService.permittedNumberOfCallsInHalfOpenState=3

# Auto-transition from OPEN to HALF_OPEN
resilience4j.circuitbreaker.instances.orderService.automaticTransitionFromOpenToHalfOpenEnabled=true
```

---

## API Endpoints

| Method | URL | Description | Response |
|--------|-----|-------------|----------|
| POST | `/api/circuit-breaker/orders` | Place order (protected) | Order + circuit state |
| GET | `/api/circuit-breaker/orders/{id}` | Get order (protected) | Order or fallback |
| GET | `/api/circuit-breaker/status` | View breaker metrics | State, failure rate, call counts |
| POST | `/api/circuit-breaker/reset` | Reset to CLOSED | Confirmation |

---

## Testing with cURL

```bash
# 1. Place order (succeeds - circuit CLOSED)
curl -X POST http://localhost:8080/api/circuit-breaker/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 1, "price": 50.00}]}'

# 2. Check status (should be CLOSED)
curl http://localhost:8080/api/circuit-breaker/status

# 3. Call multiple times rapidly (every 3rd fails, eventually trips breaker)
# Repeat this 10+ times:
curl -X POST http://localhost:8080/api/circuit-breaker/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 1, "price": 50.00}]}'

# 4. Check status again (should be OPEN after enough failures)
curl http://localhost:8080/api/circuit-breaker/status

# 5. Reset circuit breaker
curl -X POST http://localhost:8080/api/circuit-breaker/reset
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Fail fast | Immediate response instead of waiting for timeout (5s vs 30s) |
| Prevents cascading failures | Isolates failing services from healthy ones |
| Self-healing | Automatically tests recovery via HALF_OPEN state |
| Fallback support | Provides degraded but functional responses |
| Monitoring | Exposes state and metrics via actuator endpoints |
| Resource protection | Prevents thread pool exhaustion from hanging calls |

---

## Disadvantages

| Disadvantage | Mitigation |
|--------------|------------|
| Configuration complexity | Start with defaults, tune based on traffic |
| False positives | Increase slidingWindowSize and minimumNumberOfCalls |
| Stale fallback data | Use cache with TTL, mark responses as degraded |
| Testing difficulty | Use /reset endpoint, simulate failures |

---

## Related Patterns

- **Retry** (Pattern 6) - Retry within CLOSED circuit; don't retry when OPEN
- **Bulkhead** (Pattern 7) - Isolate resources per service; circuit breaker per call
- **API Gateway** (Pattern 1) - Gateway can include circuit breakers for each downstream service
- **Saga** (Pattern 3) - Circuit breaker protects individual saga steps
