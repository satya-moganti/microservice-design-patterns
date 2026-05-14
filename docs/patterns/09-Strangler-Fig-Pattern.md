# Pattern 9: Strangler Fig

## Overview

The Strangler Fig pattern enables **incremental migration** from a legacy monolithic system to a new microservice architecture by gradually routing traffic feature-by-feature.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                       STRANGLER FIG ARCHITECTURE                                     │
│                                                                                     │
│                              ┌──────────┐                                           │
│                              │  Client  │                                           │
│                              └────┬─────┘                                           │
│                                   │                                                 │
│                                   ▼                                                 │
│  ┌────────────────────────────────────────────────────────────────────────────┐     │
│  │                 STRANGLER FIG ROUTER (StranglerFigRouter.java)              │     │
│  │                                                                            │     │
│  │  migratedFeatures: Set = {"createOrder"}                                   │     │
│  │                                                                            │     │
│  │  route(feature, request):                                                  │     │
│  │      Is feature in migratedFeatures?                                       │     │
│  │          YES → Route to Modern Service                                     │     │
│  │          NO  → Route to Legacy Service                                     │     │
│  └───────────────────────┬────────────────────────────┬───────────────────────┘     │
│                          │                            │                             │
│            Migrated      │                            │  Not Migrated               │
│            Features      │                            │  Features                   │
│                          ▼                            ▼                             │
│  ┌────────────────────────────────┐  ┌────────────────────────────────┐            │
│  │   MODERN MICROSERVICE          │  │   LEGACY MONOLITH              │            │
│  │   (ModernOrderService.java)    │  │   (LegacyOrderService.java)    │            │
│  │                                │  │                                │            │
│  │   Features:                    │  │   Features:                    │            │
│  │   ✓ createOrder (migrated)     │  │   ✓ getOrder (not yet)         │            │
│  │                                │  │                                │            │
│  │   Characteristics:             │  │   Characteristics:             │            │
│  │   - Fast (instant)             │  │   - Slow (500ms delay)         │            │
│  │   - UUID-based IDs             │  │   - Timestamp-based IDs        │            │
│  │   - Event-driven               │  │   - Monolithic, coupled        │            │
│  │   - Scalable                   │  │   - Hard to maintain           │            │
│  └────────────────────────────────┘  └────────────────────────────────┘            │
│                                                                                     │
│  MIGRATION TIMELINE:                                                                │
│  ┌──────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐           │
│  │ Phase 1  │  │   Phase 2    │  │   Phase 3    │  │    Phase 4       │           │
│  │ 0%       │─▶│   50%        │─▶│   100%       │─▶│  Decommission    │           │
│  │ All→     │  │ create→Modern│  │ All→Modern   │  │  Legacy removed  │           │
│  │ Legacy   │  │ get→Legacy   │  │              │  │                  │           │
│  └──────────┘  └──────────────┘  └──────────────┘  └──────────────────┘           │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Routing Decision

```
route("createOrder", request):           route("getOrder", request):
    │                                        │
    ├── "createOrder" in                     ├── "getOrder" in
    │   migratedFeatures?                    │   migratedFeatures?
    │       │                                │       │
    │       └── YES                          │       └── NO
    │           │                            │           │
    │           ▼                            │           ▼
    │   modernService.createOrder()          │   legacyService.getOrder()
    │       │                                │       │
    │       ▼                                │       ▼
    │   Response:                            │   Response:
    │   source: "MODERN_MICROSERVICE"        │   source: "LEGACY_SYSTEM"
    │   orderId: UUID                        │   orderId: "LEGACY-timestamp"
    │   features: "async, event-driven"      │   message: "Retrieved from legacy"
    │                                        │
    │                                        │
    │   After: migrateFeature("getOrder")    │
    │   migratedFeatures = {"createOrder",   │
    │                        "getOrder"}     │
    │                                        │
    │   Now "getOrder" also routes to Modern │
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Router | [`src/main/java/com/ds/mdp/stranglerfig/StranglerFigRouter.java`](../../src/main/java/com/ds/mdp/stranglerfig/StranglerFigRouter.java) | Routes based on migration status |
| Legacy | [`src/main/java/com/ds/mdp/stranglerfig/LegacyOrderService.java`](../../src/main/java/com/ds/mdp/stranglerfig/LegacyOrderService.java) | Simulates old monolithic system |
| Modern | [`src/main/java/com/ds/mdp/stranglerfig/ModernOrderService.java`](../../src/main/java/com/ds/mdp/stranglerfig/ModernOrderService.java) | New microservice replacement |
| Controller | [`src/main/java/com/ds/mdp/stranglerfig/StranglerFigController.java`](../../src/main/java/com/ds/mdp/stranglerfig/StranglerFigController.java) | REST endpoints |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/strangler-fig/orders` | Create order (routed by migration) |
| GET | `/api/strangler-fig/orders/{orderId}` | Get order (routed by migration) |
| POST | `/api/strangler-fig/migrate/{feature}` | Migrate feature to modern |
| POST | `/api/strangler-fig/rollback/{feature}` | Rollback feature to legacy |
| GET | `/api/strangler-fig/status` | View migration progress |

---

## Testing with cURL

```bash
# Check status (createOrder=migrated, getOrder=legacy)
curl http://localhost:8080/api/strangler-fig/status

# Create order → goes to MODERN
curl -X POST http://localhost:8080/api/strangler-fig/orders \
  -H "Content-Type: application/json" -d '{"customerId": "CUST-001"}'

# Get order → goes to LEGACY
curl http://localhost:8080/api/strangler-fig/orders/ORD-001

# Migrate getOrder
curl -X POST http://localhost:8080/api/strangler-fig/migrate/getOrder

# Get order → now goes to MODERN
curl http://localhost:8080/api/strangler-fig/orders/ORD-001

# Rollback if issues
curl -X POST http://localhost:8080/api/strangler-fig/rollback/getOrder
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Zero-downtime migration | No service interruption during migration |
| Incremental risk | Migrate one feature at a time |
| Easy rollback | Revert individual features instantly |
| Parallel validation | Run both systems simultaneously |
| Measurable progress | Track migration percentage |

---

## Related Patterns

- **API Gateway** (Pattern 1) - Gateway can act as the strangler fig router
- **Service Registry** (Pattern 8) - Modern services register for discovery
- **Sidecar** (Pattern 10) - Sidecar proxy can handle routing decisions
