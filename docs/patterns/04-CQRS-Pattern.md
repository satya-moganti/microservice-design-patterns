# Pattern 4: CQRS (Command Query Responsibility Segregation)

## Overview

CQRS separates **read operations (queries)** from **write operations (commands)** into different models, allowing each to be optimized and scaled independently.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                              CQRS ARCHITECTURE                                       │
│                                                                                     │
│                              ┌──────────────┐                                       │
│                              │    CLIENT    │                                       │
│                              └──────┬───────┘                                       │
│                                     │                                               │
│                    ┌────────────────┼────────────────┐                              │
│                    │ Commands       │                │ Queries                       │
│                    │ (POST/PUT)     │                │ (GET)                         │
│                    ▼                │                ▼                               │
│  ┌─────────────────────────────┐   │   ┌─────────────────────────────┐             │
│  │      COMMAND SIDE           │   │   │       QUERY SIDE            │             │
│  │      (Write Model)          │   │   │       (Read Model)          │             │
│  │                             │   │   │                             │             │
│  │  ┌───────────────────────┐  │   │   │  ┌───────────────────────┐  │             │
│  │  │   CommandHandler.java │  │   │   │  │   QueryHandler.java  │  │             │
│  │  │                       │  │   │   │  │                       │  │             │
│  │  │  handle(CreateOrder)  │  │   │   │  │  getOrderById()      │  │             │
│  │  │  handle(UpdateStatus) │  │   │   │  │  getByCustomer()     │  │             │
│  │  └───────────┬───────────┘  │   │   │  │  getByStatus()       │  │             │
│  │              │              │   │   │  │  getAllOrders()       │  │             │
│  │              ▼              │   │   │  └───────────┬───────────┘  │             │
│  │  ┌───────────────────────┐  │   │   │              │              │             │
│  │  │    Write Store        │  │   │   │              ▼              │             │
│  │  │  (ConcurrentHashMap)  │  │   │   │  ┌───────────────────────┐  │             │
│  │  │                       │  │   │   │  │    Read Store         │  │             │
│  │  │  Key: orderId         │  │   │   │  │  (ConcurrentHashMap)  │  │             │
│  │  │  Val: Order (full)    │  │   │   │  │                       │  │             │
│  │  └───────────────────────┘  │   │   │  │  Key: orderId         │  │             │
│  │                             │   │   │  │  Val: OrderReadModel  │  │             │
│  └──────────────┬──────────────┘   │   │  │       (denormalized)  │  │             │
│                 │                   │   │  └───────────────────────┘  │             │
│                 │                   │   │              ▲              │             │
│                 │                   │   └──────────────┼──────────────┘             │
│                 │                   │                  │                             │
│                 │    ┌──────────────────────────┐      │                             │
│                 └───▶│       EVENT BUS          │──────┘                             │
│                      │     (EventBus.java)      │                                   │
│                      │                          │                                   │
│                      │  OrderCreatedEvent        │                                   │
│                      │  OrderStatusUpdatedEvent   │                                   │
│                      │                          │                                   │
│                      │  Also stores Event Log   │                                   │
│                      └──────────────────────────┘                                   │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Write Operation

```
Client: POST /api/cqrs/commands/orders
    │
    ▼
CqrsController.createOrder(order)
    │
    ▼
new CreateOrderCommand(customerId, items)
    │
    ▼
CommandHandler.handle(CreateOrderCommand)
    │
    ├── 1. Create Order object from command
    │       order = new Order(customerId, items)
    │
    ├── 2. Store in Write Store
    │       writeStore.put(orderId, order)
    │
    └── 3. Publish Event
            eventBus.publish(new OrderCreatedEvent(order))
                │
                ├── Store in Event Log (append-only)
                │
                └── Update Read Model:
                        Create OrderReadModel:
                            orderId = order.orderId
                            customerId = order.customerId
                            itemCount = items.size()  ← PRE-COMPUTED
                            totalAmount = order.totalAmount
                            status = CREATED
                            statusDescription = "Order has been created..."  ← ENRICHED
                            createdAt = order.createdAt
                        
                        readStore.put(orderId, readModel)
```

---

## Flow Diagram - Read Operation

```
Client: GET /api/cqrs/queries/orders/customer/CUST-001
    │
    ▼
CqrsController.getOrdersByCustomer("CUST-001")
    │
    ▼
QueryHandler.getOrdersByCustomer("CUST-001")
    │
    ├── Stream readStore.values()
    ├── Filter: customerId == "CUST-001"
    └── Return List<OrderReadModel>
            │
            ▼
        Response: {type: "QUERY", orders: [...], count: N}

NOTE: No joins, no computation - data is pre-denormalized
      Read model is optimized for this exact query pattern
```

---

## Write Model vs Read Model Comparison

```
┌─────────────────────────────────┐    ┌─────────────────────────────────┐
│     WRITE MODEL (Order.java)    │    │  READ MODEL (OrderReadModel.java)│
├─────────────────────────────────┤    ├─────────────────────────────────┤
│ orderId: String                 │    │ orderId: String                 │
│ customerId: String              │    │ customerId: String              │
│ items: List<OrderItem>          │    │ itemCount: int (PRE-COMPUTED)   │
│   - productId                   │    │ totalAmount: BigDecimal         │
│   - productName                 │    │ status: OrderStatus             │
│   - quantity                    │    │ statusDescription: String       │
│   - price                       │    │   (HUMAN-READABLE)              │
│ totalAmount: BigDecimal         │    │ createdAt: LocalDateTime        │
│ status: OrderStatus             │    │ lastUpdatedAt: LocalDateTime    │
│ createdAt: LocalDateTime        │    │                                 │
│ updatedAt: LocalDateTime        │    │                                 │
├─────────────────────────────────┤    ├─────────────────────────────────┤
│ Optimized for: WRITES           │    │ Optimized for: READS            │
│ Normalized (no duplication)     │    │ Denormalized (pre-computed)     │
│ Full detail for modifications   │    │ Fast queries, no joins needed   │
└─────────────────────────────────┘    └─────────────────────────────────┘
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Controller | [`src/main/java/com/ds/mdp/cqrs/CqrsController.java`](../../src/main/java/com/ds/mdp/cqrs/CqrsController.java) | REST endpoints (commands + queries) |
| Command Base | [`src/main/java/com/ds/mdp/cqrs/command/Command.java`](../../src/main/java/com/ds/mdp/cqrs/command/Command.java) | Abstract command with ID and timestamp |
| Create Command | [`src/main/java/com/ds/mdp/cqrs/command/CreateOrderCommand.java`](../../src/main/java/com/ds/mdp/cqrs/command/CreateOrderCommand.java) | Create order command |
| Update Command | [`src/main/java/com/ds/mdp/cqrs/command/UpdateOrderStatusCommand.java`](../../src/main/java/com/ds/mdp/cqrs/command/UpdateOrderStatusCommand.java) | Update status command |
| Command Handler | [`src/main/java/com/ds/mdp/cqrs/command/CommandHandler.java`](../../src/main/java/com/ds/mdp/cqrs/command/CommandHandler.java) | Processes commands, publishes events |
| Query Handler | [`src/main/java/com/ds/mdp/cqrs/query/QueryHandler.java`](../../src/main/java/com/ds/mdp/cqrs/query/QueryHandler.java) | Processes queries from read model |
| Read Model | [`src/main/java/com/ds/mdp/cqrs/query/OrderReadModel.java`](../../src/main/java/com/ds/mdp/cqrs/query/OrderReadModel.java) | Denormalized read-optimized model |
| Event Bus | [`src/main/java/com/ds/mdp/cqrs/event/EventBus.java`](../../src/main/java/com/ds/mdp/cqrs/event/EventBus.java) | Propagates events, syncs read model |
| Events | [`src/main/java/com/ds/mdp/cqrs/event/OrderCreatedEvent.java`](../../src/main/java/com/ds/mdp/cqrs/event/OrderCreatedEvent.java) | Domain events |

---

## API Endpoints

### Command Endpoints (Write Side)

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/cqrs/commands/orders` | Create a new order |
| PUT | `/api/cqrs/commands/orders/{id}/status?status=X` | Update order status |

### Query Endpoints (Read Side)

| Method | URL | Description |
|--------|-----|-------------|
| GET | `/api/cqrs/queries/orders/{id}` | Get order by ID |
| GET | `/api/cqrs/queries/orders/customer/{customerId}` | Get orders by customer |
| GET | `/api/cqrs/queries/orders/status/{status}` | Get orders by status |
| GET | `/api/cqrs/queries/orders` | Get all orders |

---

## Testing with cURL

```bash
# COMMAND: Create order
curl -X POST http://localhost:8080/api/cqrs/commands/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 3, "price": 25.00}, {"productId": "P2", "productName": "Gadget", "quantity": 1, "price": 75.00}]}'
# Note the orderId from response

# COMMAND: Update status
curl -X PUT "http://localhost:8080/api/cqrs/commands/orders/{orderId}/status?status=PAYMENT_COMPLETED"

# QUERY: Get by ID (from read model - denormalized, fast)
curl http://localhost:8080/api/cqrs/queries/orders/{orderId}

# QUERY: Get all for customer
curl http://localhost:8080/api/cqrs/queries/orders/customer/CUST-001

# QUERY: Get by status
curl http://localhost:8080/api/cqrs/queries/orders/status/PAYMENT_COMPLETED

# QUERY: Get all
curl http://localhost:8080/api/cqrs/queries/orders
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Independent scaling | Scale read replicas separately from write instances |
| Optimized models | Read model pre-computes itemCount, statusDescription |
| Different storage | Could use PostgreSQL for writes, Elasticsearch for reads |
| Simplified queries | No joins needed - data already denormalized |
| Performance | Read model tailored to specific query patterns |
| Multiple views | Can have different read models for different consumers |

---

## Disadvantages

| Disadvantage | Mitigation |
|--------------|------------|
| Eventual consistency | Read model may lag; design UI for pending states |
| Complexity | Two models to maintain; use event-driven sync |
| Event handling | Must handle failures and ordering |
| Data duplication | Acceptable trade-off for read performance |

---

## Related Patterns

- **Event Sourcing** (Pattern 5) - Natural complement; events drive read model
- **Saga** (Pattern 3) - Saga commands go through CQRS command handler
- **API Gateway** (Pattern 1) - Routes commands vs queries to different services
