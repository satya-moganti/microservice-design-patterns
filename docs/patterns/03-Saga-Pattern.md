# Pattern 3: Saga (Orchestration)

## Overview

The Saga pattern manages **distributed transactions** across multiple microservices without using two-phase commit (2PC). It breaks a transaction into a sequence of local transactions, each with a compensating action for rollback.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                          SAGA ORCHESTRATION ARCHITECTURE                              │
│                                                                                     │
│  ┌───────────────────────────────────────────────────────────────────────────────┐  │
│  │                        SAGA ORCHESTRATOR                                       │  │
│  │                        (SagaOrchestrator.java)                                │  │
│  │                                                                               │  │
│  │   Steps List: [Step1, Step2, Step3, Step4]                                    │  │
│  │   Completed:  [Step1, Step2]  ← tracks progress for compensation             │  │
│  │                                                                               │  │
│  └───────────────────────────────────────────────────────────────────────────────┘  │
│         │              │              │              │                               │
│         ▼              ▼              ▼              ▼                               │
│  ┌────────────┐ ┌────────────┐ ┌────────────┐ ┌────────────┐                       │
│  │  STEP 1    │ │  STEP 2    │ │  STEP 3    │ │  STEP 4    │                       │
│  │            │ │            │ │            │ │            │                       │
│  │ Validate   │ │  Process   │ │  Reserve   │ │  Initiate  │                       │
│  │ Order      │ │  Payment   │ │  Inventory │ │  Shipping  │                       │
│  │            │ │            │ │            │ │            │                       │
│  │ Validate   │ │ Payment    │ │ Inventory  │ │ Shipping   │                       │
│  │ OrderStep  │ │ Step.java  │ │ Step.java  │ │ Step.java  │                       │
│  │ .java      │ │            │ │            │ │            │                       │
│  ├────────────┤ ├────────────┤ ├────────────┤ ├────────────┤                       │
│  │ Compensate:│ │ Compensate:│ │ Compensate:│ │ Compensate:│                       │
│  │ Cancel     │ │ Refund     │ │ Release    │ │ Cancel     │                       │
│  │ Order      │ │ Payment    │ │ Stock      │ │ Shipment   │                       │
│  └────────────┘ └────────────┘ └────────────┘ └────────────┘                       │
│                                                                                     │
│  Shared Context: SagaContext.java                                                   │
│  ┌─────────────────────────────────────────────────────────────────────────────┐    │
│  │ order: Order | paymentId: String | inventoryReservationId: String |          │    │
│  │ shippingId: String | metadata: Map                                          │    │
│  └─────────────────────────────────────────────────────────────────────────────┘    │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Success Path

```
┌──────────┐    ┌──────────┐    ┌──────────────┐    ┌──────────────┐
│ Step 1:  │    │ Step 2:  │    │ Step 3:      │    │ Step 4:      │
│ Validate │───▶│ Payment  │───▶│ Inventory    │───▶│ Shipping     │───▶ SUCCESS
│ Order    │    │ Process  │    │ Reserve      │    │ Initiate     │
└──────────┘    └──────────┘    └──────────────┘    └──────────────┘
     │               │                │                    │
     ▼               ▼                ▼                    ▼
  VALIDATED    PAYMENT_COMPLETED  INVENTORY_RESERVED  SHIPPING_INITIATED

Context after success:
  order.status = SHIPPING_INITIATED
  paymentId = "PAY-a1b2c3d4"
  inventoryReservationId = "INV-e5f6g7h8"
  shippingId = "SHIP-i9j0k1l2"
```

---

## Flow Diagram - Failure Path (Step 3 Fails)

```
┌──────────┐    ┌──────────┐    ┌──────────────┐
│ Step 1:  │    │ Step 2:  │    │ Step 3:      │
│ Validate │───▶│ Payment  │───▶│ Inventory    │───▶ FAILURE
│ Order    │    │ Process  │    │ Reserve      │    (out of stock)
│  ✓ OK    │    │  ✓ OK    │    │  ✗ FAILED    │
└──────────┘    └──────────┘    └──────────────┘
                                       │
                                       │ TRIGGER COMPENSATION
                                       ▼
                              ┌─────────────────────┐
                              │ COMPENSATION CHAIN   │
                              │ (reverse order)      │
                              │                     │
                              │ 1. Compensate Step 2 │
                              │    → Refund Payment  │
                              │    → PAY-a1b2c3d4    │
                              │                     │
                              │ 2. Compensate Step 1 │
                              │    → Cancel Order    │
                              │    → status=CANCELLED│
                              └─────────────────────┘
                                       │
                                       ▼
                              SagaResult: FAILED
                              failedStep: "Reserve Inventory"
                              order.status: COMPENSATED
```

---

## Orchestrator Algorithm

```
execute(context):
    │
    │   completedSteps = []
    │
    │   FOR each step in [Validate, Payment, Inventory, Shipping]:
    │       │
    │       ├── TRY: success = step.execute(context)
    │       │       │
    │       │       ├── success == true?
    │       │       │       └── completedSteps.add(step)
    │       │       │           continue to next step
    │       │       │
    │       │       └── success == false?
    │       │               └── GOTO compensation
    │       │
    │       └── CATCH Exception:
    │               └── GOTO compensation
    │
    │   ALL STEPS PASSED → return SagaResult.success()
    │
    │
    │   COMPENSATION:
    │   FOR i = completedSteps.size()-1 DOWN TO 0:
    │       │
    │       └── TRY: completedSteps[i].compensate(context)
    │           CATCH: log error (manual intervention needed)
    │
    │   return SagaResult.failure(sagaName, failedStep, reason)
```

---

## Problem It Solves

In microservices, each service has its own database. Traditional ACID transactions cannot span multiple services:
- No way to ensure all-or-nothing across services
- Two-phase commit (2PC) is too slow and creates tight coupling
- Partial failures leave data in inconsistent state
- No built-in rollback mechanism across service boundaries

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Orchestrator | [`src/main/java/com/ds/mdp/saga/SagaOrchestrator.java`](../../src/main/java/com/ds/mdp/saga/SagaOrchestrator.java) | Generic saga execution engine |
| Step Interface | [`src/main/java/com/ds/mdp/saga/SagaStep.java`](../../src/main/java/com/ds/mdp/saga/SagaStep.java) | Contract for saga steps |
| Context | [`src/main/java/com/ds/mdp/saga/SagaContext.java`](../../src/main/java/com/ds/mdp/saga/SagaContext.java) | Shared data between steps |
| Result | [`src/main/java/com/ds/mdp/saga/SagaResult.java`](../../src/main/java/com/ds/mdp/saga/SagaResult.java) | Saga outcome |
| Step 1 | [`src/main/java/com/ds/mdp/saga/steps/ValidateOrderStep.java`](../../src/main/java/com/ds/mdp/saga/steps/ValidateOrderStep.java) | Order validation |
| Step 2 | [`src/main/java/com/ds/mdp/saga/steps/ProcessPaymentStep.java`](../../src/main/java/com/ds/mdp/saga/steps/ProcessPaymentStep.java) | Payment processing |
| Step 3 | [`src/main/java/com/ds/mdp/saga/steps/ReserveInventoryStep.java`](../../src/main/java/com/ds/mdp/saga/steps/ReserveInventoryStep.java) | Inventory reservation |
| Step 4 | [`src/main/java/com/ds/mdp/saga/steps/InitiateShippingStep.java`](../../src/main/java/com/ds/mdp/saga/steps/InitiateShippingStep.java) | Shipping initiation |
| Controller | [`src/main/java/com/ds/mdp/saga/SagaController.java`](../../src/main/java/com/ds/mdp/saga/SagaController.java) | REST endpoints |

---

## Step Details

| Step | Execute Action | Compensate Action | Failure Condition |
|------|---------------|-------------------|-------------------|
| ValidateOrderStep | Check items not empty, customer exists | Set status = CANCELLED | Empty items or null customerId |
| ProcessPaymentStep | Charge customer, generate PAY-xxx ID | Refund payment | Amount > 10,000 |
| ReserveInventoryStep | Reserve stock, generate INV-xxx ID | Release reservation | inventoryAvailable = false |
| InitiateShippingStep | Create shipment, generate SHIP-xxx ID | Cancel shipment | Never fails (demo) |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/saga/orders` | Execute complete order saga |
| POST | `/api/saga/toggle-inventory/{true/false}` | Toggle inventory availability |

---

## Testing with cURL

```bash
# 1. Execute saga - SUCCESS path (all steps pass)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 1, "price": 99.99}]}'

# 2. Make inventory unavailable (Step 3 will fail)
curl -X POST http://localhost:8080/api/saga/toggle-inventory/false

# 3. Execute saga - FAILURE at Step 3 (compensation triggered)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-002", "items": [{"productId": "P2", "productName": "Gadget", "quantity": 1, "price": 149.99}]}'

# 4. Restore inventory
curl -X POST http://localhost:8080/api/saga/toggle-inventory/true

# 5. Test payment failure (amount > 10000, Step 2 fails)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-003", "items": [{"productId": "P3", "productName": "Expensive", "quantity": 1, "price": 15000.00}]}'

# 6. Test validation failure (no items, Step 1 fails)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-004", "items": []}'
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| No distributed locks | Each service manages its own local transaction |
| Eventual consistency | Achieves consistency without 2PC overhead |
| Clear rollback | Each step has explicit, testable compensation |
| Audit trail | SagaResult shows exactly what happened and where |
| Loose coupling | Services don't need to know about each other |
| Scalability | No global locks means better throughput |

---

## Disadvantages

| Disadvantage | Mitigation |
|--------------|------------|
| Complexity | Use orchestrator pattern for clear flow |
| Eventual consistency | Design UI to handle pending states |
| Compensation design | Every step needs a tested rollback |
| Idempotency required | Use unique IDs (paymentId, reservationId) |
| Debugging difficulty | Log saga execution with correlation IDs |

---

## Orchestration vs Choreography

| Aspect | Orchestration (this impl) | Choreography |
|--------|--------------------------|--------------|
| Coordination | Central orchestrator controls flow | Event-driven, no coordinator |
| Coupling | Orchestrator knows all steps | Services only know their events |
| Visibility | Easy to see full flow in one place | Flow spread across services |
| Complexity | Simpler to understand and debug | More complex event chains |
| Single point of failure | Orchestrator | None (but harder to trace) |
| Best for | Complex, multi-step workflows | Simple, linear event chains |

---

## Related Patterns

- **Event Sourcing** (Pattern 5) - Store saga events for audit trail
- **CQRS** (Pattern 4) - Saga commands update write model
- **Circuit Breaker** (Pattern 2) - Protect individual saga steps
- **Retry** (Pattern 6) - Retry failed steps before compensating
