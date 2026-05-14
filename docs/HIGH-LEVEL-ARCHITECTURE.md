# High-Level Architecture Documentation

## Microservice Design Patterns - System Overview

---

## 1. System Context

This application demonstrates 10 production-grade microservice design patterns implemented as a single Spring Boot application. In a real-world deployment, each pattern would operate across distributed services. Here, they are consolidated for learning and demonstration purposes.

### Technology Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.4.5 |
| Resilience | Resilience4j 2.2.0 |
| Build | Gradle 9.x |
| API Style | REST (JSON) |

---

## 2. High-Level Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                              EXTERNAL CLIENTS                                        │
│         ┌──────────┐      ┌──────────────┐      ┌────────────────┐                  │
│         │ Web App  │      │ Mobile App   │      │ External APIs  │                  │
│         └────┬─────┘      └──────┬───────┘      └───────┬────────┘                  │
└──────────────┼───────────────────┼──────────────────────┼───────────────────────────┘
               │                   │                      │
               ▼                   ▼                      ▼
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                         PATTERN 1: API GATEWAY                                       │
│  ┌────────────────┐   ┌──────────────────┐   ┌─────────────────┐                   │
│  │ Authentication │──▶│  Rate Limiting   │──▶│ Request Routing │                   │
│  │    Filter      │   │    Filter        │   │                 │                   │
│  └────────────────┘   └──────────────────┘   └────────┬────────┘                   │
└────────────────────────────────────────────────────────┼────────────────────────────┘
                                                         │
               ┌─────────────────────────────────────────┼──────────────────┐
               │                                         │                  │
               ▼                                         ▼                  ▼
┌──────────────────────────┐  ┌──────────────────────────────┐  ┌─────────────────────┐
│ PATTERN 8: SERVICE       │  │ PATTERN 9: STRANGLER FIG     │  │ PATTERN 10: SIDECAR │
│ REGISTRY                 │  │                              │  │                     │
│ ┌──────────────────────┐ │  │  ┌────────┐    ┌─────────┐  │  │ ┌─────────────────┐ │
│ │ Service Discovery    │ │  │  │ Legacy │    │ Modern  │  │  │ │ Logging Sidecar │ │
│ │ Load Balancing       │ │  │  │ System │    │ Service │  │  │ │ Metrics Sidecar │ │
│ │ Health Monitoring    │ │  │  └────────┘    └─────────┘  │  │ │ Config Sidecar  │ │
│ └──────────────────────┘ │  └──────────────────────────────┘  │ └─────────────────┘ │
└──────────────────────────┘                                    └─────────────────────┘
               │
               ▼
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                      RESILIENCE LAYER (Patterns 2, 6, 7)                             │
│                                                                                     │
│  ┌────────────────────┐  ┌────────────────────┐  ┌────────────────────┐            │
│  │ PATTERN 2:         │  │ PATTERN 6:         │  │ PATTERN 7:         │            │
│  │ CIRCUIT BREAKER    │  │ RETRY              │  │ BULKHEAD           │            │
│  │                    │  │                    │  │                    │            │
│  │ States:            │  │ - Max 3 attempts   │  │ - Max 10 concurrent│            │
│  │ CLOSED → OPEN →   │  │ - Exponential      │  │ - Semaphore-based  │            │
│  │ HALF_OPEN          │  │   backoff          │  │ - Overflow rejected│            │
│  │ - Fallback on fail │  │ - Fallback on      │  │ - Fallback on full │            │
│  │                    │  │   exhaustion       │  │                    │            │
│  └────────────────────┘  └────────────────────┘  └────────────────────┘            │
└─────────────────────────────────────────────────────────────────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                      PATTERN 3: SAGA ORCHESTRATION                                   │
│                                                                                     │
│  ┌──────────┐    ┌──────────┐    ┌──────────────┐    ┌──────────────┐              │
│  │ Step 1:  │───▶│ Step 2:  │───▶│ Step 3:      │───▶│ Step 4:      │              │
│  │ Validate │    │ Payment  │    │ Inventory    │    │ Shipping     │              │
│  │ Order    │    │ Process  │    │ Reserve      │    │ Initiate     │              │
│  └──────────┘    └──────────┘    └──────────────┘    └──────────────┘              │
│       │               │                │                    │                       │
│       ▼               ▼                ▼                    ▼                       │
│  [Cancel Order]  [Refund Payment] [Release Stock]    [Cancel Shipment]             │
│                    (Compensation on failure - reverse order)                        │
└─────────────────────────────────────────────────────────────────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                 DATA LAYER: PATTERNS 4 & 5 (CQRS + EVENT SOURCING)                   │
│                                                                                     │
│  ┌─────────────────────────────┐         ┌─────────────────────────────┐           │
│  │     COMMAND SIDE (Write)    │         │      QUERY SIDE (Read)      │           │
│  │                             │         │                             │           │
│  │  CommandHandler             │  Event  │  QueryHandler               │           │
│  │  - CreateOrderCommand       │───Bus──▶│  - getOrderById             │           │
│  │  - UpdateStatusCommand      │         │  - getOrdersByCustomer      │           │
│  │                             │         │  - getOrdersByStatus        │           │
│  │  ┌───────────────────────┐  │         │  ┌───────────────────────┐  │           │
│  │  │ Write Store           │  │         │  │ Read Store            │  │           │
│  │  │ (Normalized)          │  │         │  │ (Denormalized)        │  │           │
│  │  └───────────────────────┘  │         │  └───────────────────────┘  │           │
│  └─────────────────────────────┘         └─────────────────────────────┘           │
│                                                                                     │
│  ┌─────────────────────────────────────────────────────────────────────┐           │
│  │                    EVENT STORE (Event Sourcing)                      │           │
│  │                                                                     │           │
│  │  Order-123: [EVENT_1] → [EVENT_2] → [EVENT_3] → ... → [EVENT_N]   │           │
│  │                                                                     │           │
│  │  Current State = replay(all events)                                 │           │
│  │  Past State   = replay(events up to version X)                      │           │
│  └─────────────────────────────────────────────────────────────────────┘           │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Request Flow - End to End

This describes what happens when a client creates an order through the entire system:

```
CLIENT
  │
  │  POST /api/gateway/orders
  │  Header: X-API-Key: api-key-demo
  │  Body: { customerId, items[] }
  │
  ▼
API GATEWAY
  │  1. AuthenticationFilter validates API key
  │  2. RateLimiterFilter checks rate (60 req/min)
  │  3. RequestRouter determines target service
  │
  ▼
SERVICE REGISTRY
  │  4. Lookup available instances of "order-service"
  │  5. Round-robin selects healthy instance
  │
  ▼
CIRCUIT BREAKER
  │  6. Check state (CLOSED = allow, OPEN = reject)
  │  7. If OPEN → return fallback response
  │  8. If CLOSED → forward to service
  │
  ▼
RETRY WRAPPER
  │  9. If call fails → wait (exponential backoff)
  │  10. Retry up to 3 times
  │  11. If all fail → invoke fallback
  │
  ▼
BULKHEAD
  │  12. Check concurrent call count (max 10)
  │  13. If full → reject with "at capacity" message
  │  14. If available → acquire slot, proceed
  │
  ▼
SAGA ORCHESTRATOR
  │  15. Step 1: Validate Order → set status VALIDATED
  │  16. Step 2: Process Payment → set status PAYMENT_COMPLETED
  │  17. Step 3: Reserve Inventory → set status INVENTORY_RESERVED
  │  18. Step 4: Initiate Shipping → set status SHIPPING_INITIATED
  │  
  │  (If any step fails → compensate all completed steps in reverse)
  │
  ▼
CQRS COMMAND HANDLER
  │  19. Persist order to Write Store
  │  20. Publish OrderCreatedEvent to Event Bus
  │
  ▼
EVENT BUS
  │  21. Event Bus receives OrderCreatedEvent
  │  22. Updates denormalized Read Model (OrderReadModel)
  │
  ▼
EVENT STORE
  │  23. Append immutable DomainEvent to event log
  │  24. Event contains: aggregateId, type, version, data, timestamp
  │
  ▼
SIDECAR (throughout the flow)
  │  25. Logging Sidecar captures request/response
  │  26. Metrics Sidecar records counts and latency
  │  27. Config Sidecar provides runtime configuration
  │
  ▼
RESPONSE → CLIENT
     { orderId, status, paymentId, shippingId }
```

---

## 4. Pattern Dependency Map

Shows which patterns depend on or interact with other patterns:

```
                    ┌─────────────────┐
                    │   API Gateway   │
                    │   (Entry Point) │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              │              │              │
              ▼              ▼              ▼
    ┌─────────────┐  ┌────────────┐  ┌──────────────┐
    │  Service    │  │ Strangler  │  │   Sidecar    │
    │  Registry   │  │    Fig     │  │ (Observes    │
    │ (Discovers) │  │ (Routes)   │  │  everything) │
    └──────┬──────┘  └────────────┘  └──────────────┘
           │
           ▼
    ┌─────────────────────────────────────┐
    │        RESILIENCE PATTERNS          │
    │  Circuit Breaker + Retry + Bulkhead │
    │  (Applied as layers around calls)   │
    └──────────────────┬──────────────────┘
                       │
                       ▼
              ┌────────────────┐
              │  Saga Pattern  │
              │ (Orchestrates  │
              │  multi-step    │
              │  transactions) │
              └────────┬───────┘
                       │
                       ▼
         ┌─────────────────────────┐
         │   CQRS + Event Sourcing │
         │   (Data persistence     │
         │    and querying)        │
         └─────────────────────────┘
```

---

## 5. Communication Patterns

| From | To | Type | Purpose |
|------|----|------|---------|
| Client | API Gateway | Synchronous REST | Entry point |
| API Gateway | Service Registry | Internal lookup | Find service instances |
| API Gateway | Downstream Services | Synchronous REST | Route requests |
| Circuit Breaker | Service | Wrapped call | Protect against failures |
| Saga Orchestrator | Steps | Sequential calls | Distributed transaction |
| Command Handler | Event Bus | Publish event | Sync read model |
| Event Bus | Query Handler | Event delivery | Update read store |
| Services | Sidecar | Local IPC | Logging, metrics, config |
| Services | Service Registry | Heartbeat | Health reporting |

---

## 6. Failure Handling Strategy

```
┌─────────────────────────────────────────────────────────────────┐
│                    FAILURE HANDLING LAYERS                        │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  Layer 1: RATE LIMITING (API Gateway)                           │
│  ├── Prevents overload before it reaches services               │
│  └── Returns 429 Too Many Requests                              │
│                                                                 │
│  Layer 2: BULKHEAD (Resource Isolation)                         │
│  ├── Limits concurrent calls per service                        │
│  └── Rejects excess with "at capacity" message                  │
│                                                                 │
│  Layer 3: CIRCUIT BREAKER (Fail Fast)                           │
│  ├── Monitors failure rate in sliding window                    │
│  ├── OPEN state: immediate fallback (no network call)           │
│  └── Self-heals via HALF_OPEN testing                           │
│                                                                 │
│  Layer 4: RETRY (Transient Fault Recovery)                      │
│  ├── Retries with exponential backoff                           │
│  ├── Max 3 attempts (1s, 2s, 4s delays)                        │
│  └── Fallback after exhaustion                                  │
│                                                                 │
│  Layer 5: SAGA COMPENSATION (Business Rollback)                 │
│  ├── If any step fails, compensate completed steps              │
│  ├── Reverse order: Shipping → Inventory → Payment → Order      │
│  └── Each compensation is idempotent                            │
│                                                                 │
│  Layer 6: GLOBAL EXCEPTION HANDLER (Catch-All)                  │
│  ├── ServiceException → 503 with error details                  │
│  ├── IllegalArgumentException → 400 Bad Request                 │
│  └── Exception → 500 Internal Server Error                      │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

## 7. Data Flow Architecture

```
┌──────────────────────────────────────────────────────────────────────────┐
│                           DATA FLOW                                        │
├──────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  WRITE PATH:                                                             │
│  ──────────                                                              │
│  Client Request                                                          │
│       │                                                                  │
│       ▼                                                                  │
│  CommandHandler.handle(CreateOrderCommand)                                │
│       │                                                                  │
│       ├──▶ Write Store (ConcurrentHashMap - normalized Order objects)     │
│       │                                                                  │
│       └──▶ EventBus.publish(OrderCreatedEvent)                           │
│                 │                                                         │
│                 ├──▶ Event Log (append-only list of all events)           │
│                 │                                                         │
│                 └──▶ QueryHandler.updateReadModel(OrderReadModel)         │
│                           │                                              │
│                           ▼                                              │
│                      Read Store (denormalized OrderReadModel)             │
│                                                                          │
│                                                                          │
│  READ PATH:                                                              │
│  ──────────                                                              │
│  Client Query                                                            │
│       │                                                                  │
│       ▼                                                                  │
│  QueryHandler.getOrderById(orderId)                                      │
│       │                                                                  │
│       ▼                                                                  │
│  Read Store ──▶ Return OrderReadModel (pre-computed, fast)               │
│                                                                          │
│                                                                          │
│  EVENT SOURCING PATH:                                                    │
│  ────────────────────                                                    │
│  EventStore.append(aggregateId, DomainEvent)                             │
│       │                                                                  │
│       ▼                                                                  │
│  Event Store: { "order-123": [Event1, Event2, Event3, ...] }             │
│       │                                                                  │
│       ▼                                                                  │
│  OrderAggregate.rebuild(events) ──▶ Current State                        │
│  OrderAggregate.rebuild(events[0..N]) ──▶ State at Version N             │
│                                                                          │
└──────────────────────────────────────────────────────────────────────────┘
```

---

## 8. Production Deployment Reference

```
┌──────────────────────────────────────────────────────────────────────────┐
│                     AWS PRODUCTION DEPLOYMENT                              │
├──────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                    INTERNET / CLIENTS                             │    │
│  └────────────────────────────┬────────────────────────────────────┘    │
│                               │                                          │
│                               ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │              AWS Application Load Balancer (ALB)                  │    │
│  │              - SSL Termination                                    │    │
│  │              - Path-based routing                                 │    │
│  └────────────────────────────┬────────────────────────────────────┘    │
│                               │                                          │
│         ┌─────────────────────┼─────────────────────┐                   │
│         │                     │                     │                   │
│         ▼                     ▼                     ▼                   │
│  ┌─────────────┐      ┌─────────────┐      ┌─────────────┐            │
│  │ ECS Task 1  │      │ ECS Task 2  │      │ ECS Task 3  │            │
│  │ (AZ-1a)     │      │ (AZ-1b)     │      │ (AZ-1c)     │            │
│  │             │      │             │      │             │            │
│  │ ┌─────────┐│      │ ┌─────────┐│      │ ┌─────────┐│            │
│  │ │ App     ││      │ │ App     ││      │ │ App     ││            │
│  │ │Container││      │ │Container││      │ │Container││            │
│  │ └─────────┘│      │ └─────────┘│      │ └─────────┘│            │
│  │ ┌─────────┐│      │ ┌─────────┐│      │ ┌─────────┐│            │
│  │ │ Sidecar ││      │ │ Sidecar ││      │ │ Sidecar ││            │
│  │ │(Envoy)  ││      │ │(Envoy)  ││      │ │(Envoy)  ││            │
│  │ └─────────┘│      │ └─────────┘│      │ └─────────┘│            │
│  └─────────────┘      └─────────────┘      └─────────────┘            │
│         │                     │                     │                   │
│         └─────────────────────┼─────────────────────┘                   │
│                               │                                          │
│                               ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                      BACKING SERVICES                             │    │
│  │                                                                   │    │
│  │  ┌──────────────┐  ┌──────────────┐  ┌──────────────────────┐   │    │
│  │  │ AWS Cloud    │  │ Amazon SQS / │  │ Amazon DynamoDB /    │   │    │
│  │  │ Map          │  │ Kafka (MSK)  │  │ RDS (PostgreSQL)     │   │    │
│  │  │              │  │              │  │                      │   │    │
│  │  │ (Service     │  │ (Event Bus)  │  │ (Event Store +       │   │    │
│  │  │  Registry)   │  │              │  │  Write/Read Models)  │   │    │
│  │  └──────────────┘  └──────────────┘  └──────────────────────┘   │    │
│  │                                                                   │    │
│  │  ┌──────────────┐  ┌──────────────┐  ┌──────────────────────┐   │    │
│  │  │ ElastiCache  │  │ CloudWatch   │  │ AWS X-Ray            │   │    │
│  │  │ (Redis)      │  │ (Logs +      │  │ (Distributed         │   │    │
│  │  │              │  │  Metrics)    │  │  Tracing)            │   │    │
│  │  │ (Read Cache) │  │              │  │                      │   │    │
│  │  └──────────────┘  └──────────────┘  └──────────────────────┘   │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                          │
└──────────────────────────────────────────────────────────────────────────┘
```

---

## 9. Pattern Selection Guide

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    WHEN TO USE WHICH PATTERN                              │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  "I need a single entry point for clients"                              │
│       └──▶ API Gateway                                                  │
│                                                                         │
│  "A downstream service keeps failing and taking my service down"        │
│       └──▶ Circuit Breaker                                              │
│                                                                         │
│  "I get occasional network timeouts"                                    │
│       └──▶ Retry Pattern                                                │
│                                                                         │
│  "One slow service is consuming all my threads"                         │
│       └──▶ Bulkhead Pattern                                             │
│                                                                         │
│  "I need a transaction across 4 microservices"                          │
│       └──▶ Saga Pattern                                                 │
│                                                                         │
│  "My reads are 100x more than writes and need different optimization"   │
│       └──▶ CQRS                                                         │
│                                                                         │
│  "I need a complete audit trail and ability to query past states"        │
│       └──▶ Event Sourcing                                               │
│                                                                         │
│  "Services scale dynamically and I can't hardcode URLs"                 │
│       └──▶ Service Registry                                             │
│                                                                         │
│  "I need to migrate from monolith without downtime"                     │
│       └──▶ Strangler Fig                                                │
│                                                                         │
│  "I want logging/metrics/config without changing business code"         │
│       └──▶ Sidecar Pattern                                              │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```
