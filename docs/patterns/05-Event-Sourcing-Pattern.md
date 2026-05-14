# Pattern 5: Event Sourcing

## Overview

Event Sourcing stores the state of an entity as a **sequence of immutable events** rather than the current state. The current state is derived by replaying all events from the beginning.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                          EVENT SOURCING ARCHITECTURE                                  │
│                                                                                     │
│  ┌─────────────────────────────────────────────────────────────────────────────┐    │
│  │                         EVENT STORE (EventStore.java)                        │    │
│  │                                                                             │    │
│  │  Storage: Map<String, List<DomainEvent>>                                    │    │
│  │                                                                             │    │
│  │  "order-abc-123":                                                           │    │
│  │  ┌─────────┐  ┌─────────────────────┐  ┌────────────────────┐  ┌────────┐  │    │
│  │  │ Event 1 │  │ Event 2             │  │ Event 3            │  │Event N │  │    │
│  │  │ v:1     │  │ v:2                 │  │ v:3                │  │ v:N    │  │    │
│  │  │         │  │                     │  │                    │  │        │  │    │
│  │  │ ORDER_  │  │ ORDER_STATUS_       │  │ ORDER_AMOUNT_      │  │  ...   │  │    │
│  │  │ CREATED │  │ CHANGED             │  │ UPDATED            │  │        │  │    │
│  │  │         │  │                     │  │                    │  │        │  │    │
│  │  │ data:   │  │ data:              │  │ data:              │  │        │  │    │
│  │  │ cust:C1 │  │ newStatus:         │  │ newAmount:         │  │        │  │    │
│  │  │ amt:100 │  │ PAYMENT_COMPLETED  │  │ 120                │  │        │  │    │
│  │  └─────────┘  └─────────────────────┘  └────────────────────┘  └────────┘  │    │
│  │                                                                             │    │
│  │  IMMUTABLE: Events are never modified or deleted                            │    │
│  │  APPEND-ONLY: New events are always added at the end                        │    │
│  └─────────────────────────────────────────────────────────────────────────────┘    │
│                                                                                     │
│  ┌─────────────────────────────────────────────────────────────────────────────┐    │
│  │                    ORDER AGGREGATE (OrderAggregate.java)                     │    │
│  │                                                                             │    │
│  │  rebuild(events):                                                           │    │
│  │      Apply Event 1 → {status:CREATED, amount:100, customer:C1}              │    │
│  │      Apply Event 2 → {status:PAYMENT_COMPLETED, amount:100, customer:C1}    │    │
│  │      Apply Event 3 → {status:PAYMENT_COMPLETED, amount:120, customer:C1}    │    │
│  │                                                                             │    │
│  │  CURRENT STATE = result of applying ALL events                              │    │
│  │  PAST STATE   = result of applying events UP TO version N                   │    │
│  └─────────────────────────────────────────────────────────────────────────────┘    │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Temporal Query

```
TRADITIONAL (current state only):
    Database: {orderId: 123, status: SHIPPED, amount: 120}
    Question: "What was the amount before the update?" → CANNOT ANSWER

EVENT SOURCING (full history):
    Event Store for order-123:
        v1: ORDER_CREATED        {customerId:"C1", totalAmount:"100"}
        v2: ORDER_STATUS_CHANGED {newStatus:"PAYMENT_COMPLETED"}
        v3: ORDER_AMOUNT_UPDATED {newAmount:"120"}
        v4: ORDER_STATUS_CHANGED {newStatus:"SHIPPED"}

    Query: "Current state?"
        → Replay v1+v2+v3+v4 = {status:SHIPPED, amount:120}

    Query: "State at version 2?"
        → Replay v1+v2 = {status:PAYMENT_COMPLETED, amount:100}

    Query: "What changed between v2 and v3?"
        → Event v3: amount changed from 100 to 120
```

---

## Flow Diagram - Write Operation

```
Client: POST /api/event-sourcing/orders
    │
    ▼
EventSourcingService.createOrder(customerId, totalAmount)
    │
    ├── Generate orderId = UUID
    ├── Get current version = eventStore.getCurrentVersion(orderId) + 1
    │
    ├── Create DomainEvent:
    │       eventId: UUID (unique)
    │       aggregateId: orderId
    │       eventType: "ORDER_CREATED"
    │       version: 1
    │       data: {customerId: "C1", totalAmount: "100"}  ← IMMUTABLE MAP
    │       occurredAt: LocalDateTime.now()
    │
    └── eventStore.append(orderId, event)
            │
            └── store.computeIfAbsent(orderId, k -> new ArrayList<>()).add(event)

NO STATE IS STORED - only the event is persisted
State is DERIVED by replaying events when needed
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Event Store | [`src/main/java/com/ds/mdp/eventsourcing/EventStore.java`](../../src/main/java/com/ds/mdp/eventsourcing/EventStore.java) | Persists and retrieves domain events |
| Domain Event | [`src/main/java/com/ds/mdp/eventsourcing/DomainEvent.java`](../../src/main/java/com/ds/mdp/eventsourcing/DomainEvent.java) | Immutable event record |
| Aggregate | [`src/main/java/com/ds/mdp/eventsourcing/OrderAggregate.java`](../../src/main/java/com/ds/mdp/eventsourcing/OrderAggregate.java) | Rebuilds state from events |
| Service | [`src/main/java/com/ds/mdp/eventsourcing/EventSourcingService.java`](../../src/main/java/com/ds/mdp/eventsourcing/EventSourcingService.java) | Business operations |
| Controller | [`src/main/java/com/ds/mdp/eventsourcing/EventSourcingController.java`](../../src/main/java/com/ds/mdp/eventsourcing/EventSourcingController.java) | REST endpoints |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/event-sourcing/orders` | Create order (appends ORDER_CREATED event) |
| PUT | `/api/event-sourcing/orders/{id}/status?status=X` | Update status (appends event) |
| PUT | `/api/event-sourcing/orders/{id}/amount?amount=X` | Update amount (appends event) |
| GET | `/api/event-sourcing/orders/{id}` | Get current state (replays ALL events) |
| GET | `/api/event-sourcing/orders/{id}/version/{v}` | Get state at version (temporal query) |
| GET | `/api/event-sourcing/orders/{id}/history` | Get complete event history |

---

## Testing with cURL

```bash
# 1. Create order (appends v1 event)
curl -X POST http://localhost:8080/api/event-sourcing/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "totalAmount": 100.00}'
# Save orderId from response

# 2. Update status (appends v2 event)
curl -X PUT "http://localhost:8080/api/event-sourcing/orders/{orderId}/status?status=PAYMENT_COMPLETED"

# 3. Update amount (appends v3 event)
curl -X PUT "http://localhost:8080/api/event-sourcing/orders/{orderId}/amount?amount=120.00"

# 4. Get CURRENT state (replays v1+v2+v3)
curl http://localhost:8080/api/event-sourcing/orders/{orderId}

# 5. Temporal query: state at v1 (only ORDER_CREATED)
curl http://localhost:8080/api/event-sourcing/orders/{orderId}/version/1

# 6. Temporal query: state at v2 (ORDER_CREATED + STATUS_CHANGED)
curl http://localhost:8080/api/event-sourcing/orders/{orderId}/version/2

# 7. Full event history (all events with timestamps)
curl http://localhost:8080/api/event-sourcing/orders/{orderId}/history
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Complete audit trail | Every change permanently recorded with timestamp |
| Temporal queries | Reconstruct state at any point in time |
| Event replay | Debug issues by replaying event sequence |
| Natural CQRS fit | Events drive read model updates |
| Undo capability | Apply compensating events to reverse changes |
| Analytics | Rich event data for business intelligence |

---

## Disadvantages

| Disadvantage | Mitigation |
|--------------|------------|
| Storage growth | Use snapshots every N events |
| Rebuild performance | Cache current state, snapshot periodically |
| Schema evolution | Version events, implement upcasting |
| Eventual consistency | Accept and design for it |
| Learning curve | Different mental model from CRUD |

---

## Related Patterns

- **CQRS** (Pattern 4) - Events from sourcing drive CQRS read model updates
- **Saga** (Pattern 3) - Saga steps can be stored as events
- **Sidecar** (Pattern 10) - Sidecar can ship events to external systems
