# Microservice Design Patterns - Architecture Diagrams (Mermaid)

## Overview

This document provides Mermaid-format diagrams that render natively on GitHub/GitLab. For text-based architecture documentation with detailed flow explanations, see:

- [HIGH-LEVEL-ARCHITECTURE.md](HIGH-LEVEL-ARCHITECTURE.md) - System overview, request flows, deployment reference
- [LOW-LEVEL-ARCHITECTURE.md](LOW-LEVEL-ARCHITECTURE.md) - Component internals, algorithms, data structures

## High-Level Architecture

This document provides both high-level and low-level architecture diagrams for the Microservice Design Patterns implementation using text-based diagrams (Mermaid format, renderable in GitHub/GitLab/IDE plugins).

---

## 1. HIGH-LEVEL SYSTEM ARCHITECTURE

### Overall System Context Diagram

```mermaid
graph TB
    subgraph Clients
        WEB[Web Application]
        MOB[Mobile App]
        EXT[External Systems]
    end

    subgraph API_LAYER[API Layer]
        GW[API Gateway<br/>Authentication | Rate Limiting | Routing]
    end

    subgraph CORE_SERVICES[Core Microservices]
        OS[Order Service]
        PS[Payment Service]
        IS[Inventory Service]
        SS[Shipping Service]
        NS[Notification Service]
    end

    subgraph INFRASTRUCTURE[Infrastructure Patterns]
        SR[Service Registry<br/>Discovery & Load Balancing]
        CB[Circuit Breaker<br/>Fault Tolerance]
        BH[Bulkhead<br/>Isolation]
        RT[Retry<br/>Transient Fault Handling]
    end

    subgraph DATA_LAYER[Data & Event Layer]
        ES[Event Store<br/>Event Sourcing]
        EB[Event Bus<br/>CQRS Sync]
        WM[Write Model]
        RM[Read Model]
    end

    subgraph CROSS_CUTTING[Cross-Cutting Concerns]
        SC[Sidecar<br/>Logging | Metrics | Config]
    end

    subgraph MIGRATION[Migration Strategy]
        SF[Strangler Fig Router]
        LS[Legacy System]
        MS[Modern Services]
    end

    WEB --> GW
    MOB --> GW
    EXT --> GW

    GW --> SR
    SR --> OS
    SR --> PS
    SR --> IS
    SR --> SS

    OS --> CB
    OS --> RT
    OS --> BH
    CB --> PS
    CB --> IS

    OS --> ES
    OS --> EB
    EB --> RM

    OS --> SC
    PS --> SC
    IS --> SC

    SF --> LS
    SF --> MS
```

### High-Level Request Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant GW as API Gateway
    participant SR as Service Registry
    participant CB as Circuit Breaker
    participant OS as Order Service
    participant PS as Payment Service
    participant IS as Inventory Service
    participant ES as Event Store

    C->>GW: POST /api/gateway/orders
    GW->>GW: Authenticate (API Key)
    GW->>GW: Rate Limit Check
    GW->>SR: Discover Order Service
    SR-->>GW: Instance: order-service:8081
    GW->>CB: Forward Request (protected)
    CB->>OS: Create Order
    OS->>ES: Append ORDER_CREATED Event
    OS->>PS: Process Payment (via Saga)
    PS-->>OS: Payment Confirmed
    OS->>IS: Reserve Inventory (via Saga)
    IS-->>OS: Inventory Reserved
    OS-->>CB: Order Created
    CB-->>GW: Response
    GW-->>C: 200 OK {orderId, status}
```

---

## 2. LOW-LEVEL ARCHITECTURE DIAGRAMS

### 2.1 API Gateway - Internal Architecture

```mermaid
graph LR
    subgraph API_GATEWAY[API Gateway Layer]
        direction TB
        REQ[Incoming Request]
        AF[AuthenticationFilter<br/>- Validate API Key<br/>- Check permissions]
        RL[RateLimiterFilter<br/>- Sliding window<br/>- Per-client buckets]
        RR[RequestRouter<br/>- Route to service<br/>- Response aggregation]
        RESP[Response]

        REQ --> AF
        AF -->|Authenticated| RL
        AF -->|Unauthorized| RESP
        RL -->|Allowed| RR
        RL -->|Rate Limited| RESP
        RR --> RESP
    end

    subgraph DOWNSTREAM[Downstream Services]
        S1[Order Service]
        S2[Payment Service]
        S3[Inventory Service]
    end

    RR --> S1
    RR --> S2
    RR --> S3
```

### 2.2 Circuit Breaker - State Machine

```mermaid
stateDiagram-v2
    [*] --> CLOSED

    CLOSED --> OPEN: Failure rate >= 50%<br/>(within sliding window of 10 calls)
    CLOSED --> CLOSED: Success / Failure below threshold

    OPEN --> HALF_OPEN: After 5s wait duration
    OPEN --> OPEN: All calls rejected<br/>(fallback invoked)

    HALF_OPEN --> CLOSED: 3 permitted calls succeed
    HALF_OPEN --> OPEN: Any permitted call fails

    note right of CLOSED
        Normal operation
        All requests pass through
        Monitoring failure rate
    end note

    note right of OPEN
        Fail-fast mode
        Requests short-circuited
        Fallback response returned
    end note

    note right of HALF_OPEN
        Testing recovery
        Limited requests allowed
        Evaluating service health
    end note
```

### 2.3 Saga Pattern - Orchestration Flow

```mermaid
graph TB
    subgraph SAGA_ORCHESTRATOR[Saga Orchestrator - OrderSaga]
        direction TB
        START((Start))
        V[Step 1: ValidateOrderStep<br/>- Check items exist<br/>- Validate customer ID]
        P[Step 2: ProcessPaymentStep<br/>- Charge customer<br/>- Generate paymentId]
        I[Step 3: ReserveInventoryStep<br/>- Reserve items<br/>- Generate reservationId]
        S[Step 4: InitiateShippingStep<br/>- Create shipment<br/>- Generate shippingId]
        SUCCESS((Success))
        FAIL((Failed))

        START --> V
        V -->|Success| P
        V -->|Fail| FAIL
        P -->|Success| I
        P -->|Fail| COMP_V
        I -->|Success| S
        I -->|Fail| COMP_P
        S -->|Success| SUCCESS
        S -->|Fail| COMP_I
    end

    subgraph COMPENSATION[Compensation Chain - Reverse Order]
        COMP_I[Compensate: Release Inventory]
        COMP_P[Compensate: Refund Payment]
        COMP_V[Compensate: Cancel Order]

        COMP_I --> COMP_P
        COMP_P --> COMP_V
        COMP_V --> FAIL
    end
```

### 2.4 CQRS - Command & Query Separation

```mermaid
graph TB
    subgraph WRITE_SIDE[Command Side - Write Model]
        CC[CqrsController<br/>POST/PUT endpoints]
        CH[CommandHandler<br/>- CreateOrderCommand<br/>- UpdateOrderStatusCommand]
        WS[(Write Store<br/>ConcurrentHashMap)]

        CC -->|Command| CH
        CH -->|Persist| WS
    end

    subgraph EVENT_SYNC[Event Synchronization]
        EB[EventBus<br/>- OrderCreatedEvent<br/>- OrderStatusUpdatedEvent]
        EL[(Event Log)]

        CH -->|Publish Event| EB
        EB -->|Store| EL
    end

    subgraph READ_SIDE[Query Side - Read Model]
        QC[CqrsController<br/>GET endpoints]
        QH[QueryHandler<br/>- getOrderById<br/>- getOrdersByCustomer<br/>- getOrdersByStatus]
        RS[(Read Store<br/>Denormalized<br/>OrderReadModel)]

        EB -->|Update| RS
        QC -->|Query| QH
        QH -->|Read| RS
    end

    style WRITE_SIDE fill:#ffe0b2
    style READ_SIDE fill:#c8e6c9
    style EVENT_SYNC fill:#bbdefb
```

### 2.5 Event Sourcing - Event Store Architecture

```mermaid
graph TB
    subgraph COMMANDS[Commands]
        C1[Create Order]
        C2[Update Status]
        C3[Update Amount]
    end

    subgraph EVENT_STORE[Event Store]
        direction TB
        ES[(Event Store<br/>aggregateId → List of Events)]

        E1[Event 1: ORDER_CREATED<br/>v1 | customerId, amount]
        E2[Event 2: ORDER_STATUS_CHANGED<br/>v2 | newStatus]
        E3[Event 3: ORDER_AMOUNT_UPDATED<br/>v3 | newAmount]

        ES --- E1
        ES --- E2
        ES --- E3
    end

    subgraph AGGREGATE[Order Aggregate - State Rebuild]
        OA[OrderAggregate.rebuild<br/>- Apply each event sequentially<br/>- Derive current state]
        STATE[Current State:<br/>orderId, customerId,<br/>totalAmount, status, version]

        OA --> STATE
    end

    subgraph TEMPORAL[Temporal Queries]
        TQ1[State at Version 1]
        TQ2[State at Version 2]
        TQ3[Current State - Version 3]
    end

    C1 -->|Append| ES
    C2 -->|Append| ES
    C3 -->|Append| ES

    ES -->|Replay All| OA
    ES -->|Replay to v1| TQ1
    ES -->|Replay to v2| TQ2
    ES -->|Replay to v3| TQ3
```

### 2.6 Retry Pattern - Execution Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant RS as RetryService
    participant EXT as External Service

    C->>RS: callExternalService("REQ-001")

    RS->>EXT: Attempt 1
    EXT-->>RS: ❌ TransientFailure

    Note over RS: Wait 1s (exponential backoff)

    RS->>EXT: Attempt 2
    EXT-->>RS: ❌ TransientFailure

    Note over RS: Wait 2s (1s × multiplier 2)

    RS->>EXT: Attempt 3 (final)
    EXT-->>RS: ✅ Success

    RS-->>C: "Success on attempt 3"

    Note over RS: If attempt 3 also fails:
    Note over RS: → Fallback method invoked
    Note over RS: → Returns degraded response
```

### 2.7 Bulkhead Pattern - Resource Isolation

```mermaid
graph TB
    subgraph REQUESTS[Incoming Requests]
        R1[Request 1]
        R2[Request 2]
        R3[Request 3]
        R4[...]
        R11[Request 11]
        R12[Request 12]
    end

    subgraph BULKHEAD[Bulkhead - Max 10 Concurrent]
        direction TB
        POOL[Semaphore Pool<br/>Capacity: 10<br/>Wait Duration: 10ms]

        SLOT1[Slot 1 ✅]
        SLOT2[Slot 2 ✅]
        SLOT3[Slot 3 ✅]
        SLOTN[... Slot 10 ✅]
    end

    subgraph OVERFLOW[Overflow - Rejected]
        FB[Fallback Response<br/>"Service at capacity"]
    end

    subgraph SERVICE[Order Processing]
        PROC[processOrder<br/>~2s processing time]
    end

    R1 --> POOL
    R2 --> POOL
    R3 --> POOL
    R4 --> POOL
    POOL --> SLOT1
    POOL --> SLOT2
    POOL --> SLOT3
    POOL --> SLOTN

    R11 -->|Rejected| FB
    R12 -->|Rejected| FB

    SLOT1 --> PROC
    SLOT2 --> PROC
    SLOT3 --> PROC
    SLOTN --> PROC

    style OVERFLOW fill:#ffcdd2
    style BULKHEAD fill:#c8e6c9
```

### 2.8 Service Registry - Discovery & Load Balancing

```mermaid
graph TB
    subgraph REGISTRY[Service Registry]
        REG[(Registry Store<br/>serviceId → ServiceInstance)]
        LB[Round-Robin<br/>Load Balancer]
        HC[Health Checker<br/>Heartbeat Monitor]
    end

    subgraph INSTANCES[Service Instances]
        OS1[order-service-1<br/>10.0.1.1:8081<br/>Status: UP]
        OS2[order-service-2<br/>10.0.1.2:8081<br/>Status: UP]
        OS3[order-service-3<br/>10.0.1.3:8081<br/>Status: DOWN]
        PS1[payment-service-1<br/>10.0.2.1:8082<br/>Status: UP]
    end

    subgraph LIFECYCLE[Instance Lifecycle]
        REGISTER[Register on Startup]
        HEARTBEAT[Send Heartbeat<br/>Every 30s]
        DEREGISTER[Deregister on Shutdown]
        EVICT[Evict if No Heartbeat]
    end

    OS1 -->|Register| REG
    OS2 -->|Register| REG
    OS3 -->|Register| REG
    PS1 -->|Register| REG

    OS1 -->|Heartbeat| HC
    OS2 -->|Heartbeat| HC
    PS1 -->|Heartbeat| HC

    HC -->|Mark DOWN| OS3

    LB -->|Request 1| OS1
    LB -->|Request 2| OS2
    LB -->|Request 3| OS1
```

### 2.9 Strangler Fig - Migration Architecture

```mermaid
graph TB
    subgraph CLIENT[Client Requests]
        CR[All Requests]
    end

    subgraph ROUTER[Strangler Fig Router]
        direction TB
        CHECK{Feature<br/>Migrated?}
        MF[(Migrated Features Set<br/>- createOrder ✅<br/>- getOrder ❌)]
    end

    subgraph MODERN[Modern Microservice]
        MS[ModernOrderService<br/>- Fast, async<br/>- Event-driven<br/>- Scalable]
    end

    subgraph LEGACY[Legacy Monolith]
        LS[LegacyOrderService<br/>- Slow, coupled<br/>- Hard to maintain<br/>- Monolithic]
    end

    subgraph MIGRATION_PHASES[Migration Phases]
        P1[Phase 1: 0% Modern<br/>All → Legacy]
        P2[Phase 2: 50% Modern<br/>createOrder → Modern<br/>getOrder → Legacy]
        P3[Phase 3: 100% Modern<br/>All → Modern]
        P4[Phase 4: Decommission<br/>Legacy removed]

        P1 --> P2 --> P3 --> P4
    end

    CR --> CHECK
    CHECK -->|Yes| MS
    CHECK -->|No| LS
    CHECK --- MF

    style MODERN fill:#c8e6c9
    style LEGACY fill:#ffcdd2
    style ROUTER fill:#fff9c4
```

### 2.10 Sidecar Pattern - Component Architecture

```mermaid
graph TB
    subgraph POD[Service Pod / Container Group]
        subgraph MAIN[Main Service Container]
            SVC[Business Logic<br/>Order Processing]
        end

        subgraph SIDECARS[Sidecar Containers]
            LOG[Logging Sidecar<br/>- Structured logs<br/>- Request/Response capture<br/>- Log aggregation]
            MET[Metrics Sidecar<br/>- Request counts<br/>- Success/Failure rates<br/>- Latency tracking]
            CFG[Config Sidecar<br/>- Dynamic config<br/>- Feature flags<br/>- Hot reload]
        end
    end

    subgraph EXTERNAL[External Infrastructure]
        ELK[Log Aggregator<br/>ELK / CloudWatch]
        PROM[Metrics Backend<br/>Prometheus / CloudWatch]
        CONSUL[Config Store<br/>Consul / Parameter Store]
    end

    SVC <-->|Pre/Post Processing| LOG
    SVC <-->|Record Metrics| MET
    SVC <-->|Read Config| CFG

    LOG -->|Ship Logs| ELK
    MET -->|Export Metrics| PROM
    CFG <-->|Sync Config| CONSUL

    style MAIN fill:#bbdefb
    style SIDECARS fill:#fff9c4
```

---

## 3. COMPLETE SYSTEM INTERACTION DIAGRAM

### End-to-End Order Processing Flow

```mermaid
graph TB
    subgraph ENTRY[Entry Point]
        CLIENT[Client]
    end

    subgraph GATEWAY[Pattern 1: API Gateway]
        AUTH[Authentication]
        RATE[Rate Limiting]
        ROUTE[Request Routing]
    end

    subgraph DISCOVERY[Pattern 8: Service Registry]
        REG[Registry Lookup]
        LB[Load Balance]
    end

    subgraph RESILIENCE[Patterns 2, 6, 7: Resilience]
        CB[Circuit Breaker]
        RETRY[Retry with Backoff]
        BULK[Bulkhead Isolation]
    end

    subgraph TRANSACTION[Pattern 3: Saga]
        ORCH[Saga Orchestrator]
        S1[Validate]
        S2[Payment]
        S3[Inventory]
        S4[Shipping]
    end

    subgraph DATA[Patterns 4 & 5: CQRS + Event Sourcing]
        CMD[Command Handler]
        EVT[Event Store]
        EBUS[Event Bus]
        QUERY[Query Handler]
        READ[Read Model]
    end

    subgraph INFRA[Pattern 10: Sidecar]
        LOGS[Logging]
        METRICS[Metrics]
        CONFIG[Config]
    end

    subgraph MIGRATION_LAYER[Pattern 9: Strangler Fig]
        SFIG[Migration Router]
    end

    CLIENT --> AUTH --> RATE --> ROUTE
    ROUTE --> REG --> LB
    LB --> CB --> RETRY --> BULK
    BULK --> ORCH
    ORCH --> S1 --> S2 --> S3 --> S4
    S1 --> CMD
    CMD --> EVT
    EVT --> EBUS --> READ
    QUERY --> READ

    ORCH -.-> LOGS
    ORCH -.-> METRICS
    ORCH -.-> CONFIG

    ROUTE -.->|Legacy features| SFIG

    style GATEWAY fill:#e1bee7
    style RESILIENCE fill:#ffcdd2
    style TRANSACTION fill:#fff9c4
    style DATA fill:#c8e6c9
    style INFRA fill:#b3e5fc
```

---

## 4. DEPLOYMENT ARCHITECTURE (Production Reference)

```mermaid
graph TB
    subgraph CLOUD[AWS / Cloud Deployment]
        subgraph AZ1[Availability Zone 1]
            subgraph ECS1[ECS / EKS Cluster]
                GW1[API Gateway Instance 1]
                OS1[Order Service 1]
                PS1[Payment Service 1]
            end
        end

        subgraph AZ2[Availability Zone 2]
            subgraph ECS2[ECS / EKS Cluster]
                GW2[API Gateway Instance 2]
                OS2[Order Service 2]
                PS2[Payment Service 2]
            end
        end

        subgraph SHARED[Shared Services]
            ALB[Application Load Balancer]
            EUREKA[Service Registry<br/>Eureka / Cloud Map]
            KAFKA[Event Bus<br/>Kafka / SQS]
            RDS[(Write DB<br/>RDS / DynamoDB)]
            REDIS[(Read Cache<br/>ElastiCache)]
            S3[(Event Store<br/>S3 / DynamoDB)]
        end

        subgraph OBSERVABILITY[Observability]
            CW[CloudWatch<br/>Metrics & Logs]
            XRAY[X-Ray<br/>Distributed Tracing]
        end
    end

    ALB --> GW1
    ALB --> GW2
    GW1 --> EUREKA
    GW2 --> EUREKA
    EUREKA --> OS1
    EUREKA --> OS2
    OS1 --> KAFKA
    OS2 --> KAFKA
    KAFKA --> RDS
    KAFKA --> REDIS
    OS1 --> S3
    OS2 --> S3

    OS1 -.-> CW
    OS2 -.-> CW
    OS1 -.-> XRAY
    OS2 -.-> XRAY

    style AZ1 fill:#e8f5e9
    style AZ2 fill:#e3f2fd
    style SHARED fill:#fff3e0
    style OBSERVABILITY fill:#fce4ec
```

---

## 5. CLASS DIAGRAM - Core Domain Model

```mermaid
classDiagram
    class Order {
        -String orderId
        -String customerId
        -List~OrderItem~ items
        -BigDecimal totalAmount
        -OrderStatus status
        -LocalDateTime createdAt
        -LocalDateTime updatedAt
        +Order()
        +Order(customerId, items)
        +getOrderId() String
        +setStatus(OrderStatus) void
    }

    class OrderItem {
        -String productId
        -String productName
        -int quantity
        -BigDecimal price
    }

    class OrderStatus {
        <<enumeration>>
        CREATED
        VALIDATED
        PAYMENT_PENDING
        PAYMENT_COMPLETED
        PAYMENT_FAILED
        INVENTORY_RESERVED
        INVENTORY_FAILED
        SHIPPING_INITIATED
        SHIPPED
        DELIVERED
        CANCELLED
        COMPENSATED
    }

    class SagaOrchestrator~T~ {
        -String sagaName
        -List~SagaStep~ steps
        -List~SagaStep~ completedSteps
        +addStep(SagaStep) SagaOrchestrator
        +execute(T context) SagaResult
        -compensate(T context) void
    }

    class SagaStep~T~ {
        <<interface>>
        +getName() String
        +execute(T context) boolean
        +compensate(T context) void
    }

    class EventStore {
        -Map store
        +append(aggregateId, DomainEvent) void
        +getEvents(aggregateId) List
        +getEventsUpToVersion(aggregateId, version) List
    }

    class DomainEvent {
        -String eventId
        -String aggregateId
        -String eventType
        -int version
        -Map data
        -LocalDateTime occurredAt
    }

    Order --> OrderItem : contains
    Order --> OrderStatus : has
    SagaOrchestrator --> SagaStep : orchestrates
    EventStore --> DomainEvent : stores
```

---

## 6. PATTERN INTERACTION MAP

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        MICROSERVICE DESIGN PATTERNS                          │
│                         Interaction & Dependencies                           │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│   ┌──────────────┐         ┌──────────────────┐                            │
│   │  API Gateway │────────▶│ Service Registry │                            │
│   │  (Entry)     │         │ (Discovery)      │                            │
│   └──────┬───────┘         └────────┬─────────┘                            │
│          │                          │                                       │
│          ▼                          ▼                                       │
│   ┌──────────────┐         ┌──────────────────┐                            │
│   │   Strangler  │         │  Circuit Breaker │◀──── Retry ◀──── Bulkhead  │
│   │   Fig Router │         │  (Protection)    │      (Backoff)   (Isolation)│
│   └──────┬───────┘         └────────┬─────────┘                            │
│          │                          │                                       │
│          ▼                          ▼                                       │
│   ┌──────────────┐         ┌──────────────────┐                            │
│   │ Legacy  OR   │         │  Saga Pattern    │                            │
│   │ Modern Svc   │         │  (Transactions)  │                            │
│   └──────────────┘         └────────┬─────────┘                            │
│                                     │                                       │
│                                     ▼                                       │
│                            ┌──────────────────┐                             │
│                            │  CQRS + Event    │                             │
│                            │  Sourcing (Data) │                             │
│                            └────────┬─────────┘                             │
│                                     │                                       │
│                                     ▼                                       │
│                            ┌──────────────────┐                             │
│                            │    Sidecar       │                             │
│                            │ (Observability)  │                             │
│                            └──────────────────┘                             │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## How to Render These Diagrams

1. **GitHub/GitLab**: Mermaid diagrams render natively in markdown files
2. **VS Code**: Install "Markdown Preview Mermaid Support" extension
3. **IntelliJ IDEA**: Install "Mermaid" plugin
4. **Online**: Paste into [mermaid.live](https://mermaid.live) for interactive editing
5. **Export**: Use Mermaid CLI (`mmdc`) to export as PNG/SVG:
   ```bash
   npm install -g @mermaid-js/mermaid-cli
   mmdc -i ARCHITECTURE.md -o architecture.png
   ```
