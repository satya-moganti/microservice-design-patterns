# Microservice Design Patterns - Complete Implementation Guide

## Overview

This project implements **10 essential microservice design patterns** using Spring Boot 4.0.6 and Java 17. Each pattern is fully functional with REST API endpoints for demonstration and testing.

---

## Table of Contents

1. [API Gateway Pattern](#1-api-gateway-pattern)
2. [Circuit Breaker Pattern](#2-circuit-breaker-pattern)
3. [Saga Pattern (Orchestration)](#3-saga-pattern-orchestration)
4. [CQRS Pattern](#4-cqrs-pattern)
5. [Event Sourcing Pattern](#5-event-sourcing-pattern)
6. [Retry Pattern](#6-retry-pattern)
7. [Bulkhead Pattern](#7-bulkhead-pattern)
8. [Service Registry / Discovery Pattern](#8-service-registry--discovery-pattern)
9. [Strangler Fig Pattern](#9-strangler-fig-pattern)
10. [Sidecar Pattern](#10-sidecar-pattern)

---

## Architecture Diagrams

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for complete high-level and low-level architecture diagrams including:
- System Context Diagram
- Request Flow Sequence Diagrams
- State Machine Diagrams (Circuit Breaker)
- Saga Compensation Flow
- CQRS Read/Write Separation
- Event Sourcing Timeline
- Deployment Architecture (AWS reference)
- Class Diagrams

---

## Running the Application

```bash
./gradlew bootRun
```

The application starts on `http://localhost:8080`. Visit the root URL to see all available patterns and endpoints.

---

## 1. API Gateway Pattern

### What It Is
The API Gateway provides a **single entry point** for all client requests to the microservice ecosystem. It acts as a reverse proxy that routes requests to appropriate backend services.

### Package
`com.ds.mdp.apigateway`

### Key Components
- `ApiGatewayController` - Main gateway endpoint
- `RequestRouter` - Routes requests to downstream services
- `AuthenticationFilter` - Validates API keys
- `RateLimiterFilter` - Sliding window rate limiting

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/gateway/orders` | Create order through gateway |
| GET | `/api/gateway/orders/{orderId}` | Query order through gateway |
| GET | `/api/gateway/health` | Gateway health check |

### Usage Example
```bash
# Create order through gateway (requires API key)
curl -X POST http://localhost:8080/api/gateway/orders \
  -H "Content-Type: application/json" \
  -H "X-API-Key: api-key-demo" \
  -d '{
    "customerId": "CUST-001",
    "items": [{"productId": "P1", "productName": "Widget", "quantity": 2, "price": 29.99}]
  }'
```

### Advantages
- **Single entry point** - Simplifies client communication
- **Cross-cutting concerns** - Auth, rate limiting, logging in one place
- **Protocol translation** - Can convert between protocols (REST, gRPC, WebSocket)
- **Load balancing** - Distributes traffic across service instances
- **API composition** - Aggregates responses from multiple services

### When to Use
- Multiple clients need to access multiple microservices
- You need centralized authentication and authorization
- You want to decouple clients from internal service structure

---

## 2. Circuit Breaker Pattern

### What It Is
The Circuit Breaker prevents **cascading failures** by monitoring calls to external services and short-circuiting requests when failures exceed a threshold.

### Package
`com.ds.mdp.circuitbreaker`

### Key Components
- `CircuitBreakerOrderService` - Service with circuit breaker protection
- `CircuitBreakerController` - REST endpoints

### States
```
CLOSED → (failures exceed threshold) → OPEN → (timeout) → HALF_OPEN → (test calls succeed) → CLOSED
                                                                      → (test calls fail) → OPEN
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/circuit-breaker/orders` | Place order (protected) |
| GET | `/api/circuit-breaker/orders/{id}` | Get order (protected) |
| GET | `/api/circuit-breaker/status` | View circuit breaker state |
| POST | `/api/circuit-breaker/reset` | Reset circuit breaker |

### Usage Example
```bash
# Place order (every 3rd call simulates failure)
curl -X POST http://localhost:8080/api/circuit-breaker/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 1, "price": 50.00}]}'

# Check circuit breaker status
curl http://localhost:8080/api/circuit-breaker/status
```

### Configuration (application.properties)
```properties
resilience4j.circuitbreaker.instances.orderService.slidingWindowSize=10
resilience4j.circuitbreaker.instances.orderService.failureRateThreshold=50
resilience4j.circuitbreaker.instances.orderService.waitDurationInOpenState=5s
```

### Advantages
- **Fail fast** - Immediate response instead of waiting for timeout
- **Prevents cascading failures** - Isolates failing services
- **Self-healing** - Automatically tests recovery
- **Fallback support** - Provides degraded functionality

### When to Use
- Calling external/remote services that may be unreliable
- Downstream services have variable response times
- You need to protect against cascading failures

---

## 3. Saga Pattern (Orchestration)

### What It Is
The Saga pattern manages **distributed transactions** across multiple microservices without using two-phase commit. Each step has a compensating action for rollback.

### Package
`com.ds.mdp.saga`

### Key Components
- `SagaOrchestrator` - Coordinates saga execution
- `SagaStep` - Interface for saga steps
- `SagaContext` - Shared context across steps
- Steps: `ValidateOrderStep` → `ProcessPaymentStep` → `ReserveInventoryStep` → `InitiateShippingStep`

### Flow
```
Validate Order → Process Payment → Reserve Inventory → Initiate Shipping
     ↓ (fail)        ↓ (fail)          ↓ (fail)
  Cancel Order    Refund Payment    Release Inventory
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/saga/orders` | Execute complete order saga |
| POST | `/api/saga/toggle-inventory/{bool}` | Toggle inventory availability |

### Usage Example
```bash
# Execute saga (success path)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "items": [{"productId": "P1", "productName": "Widget", "quantity": 1, "price": 99.99}]
  }'

# Make inventory unavailable (triggers compensation)
curl -X POST http://localhost:8080/api/saga/toggle-inventory/false

# Execute saga again (will fail at inventory step and compensate)
curl -X POST http://localhost:8080/api/saga/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-002",
    "items": [{"productId": "P2", "productName": "Gadget", "quantity": 1, "price": 149.99}]
  }'
```

### Advantages
- **No distributed locks** - Each service manages its own transaction
- **Eventual consistency** - Achieves consistency without 2PC
- **Compensating transactions** - Clean rollback on failure
- **Visibility** - Clear audit trail of what happened

### When to Use
- Operations span multiple microservices
- You need transactional guarantees without distributed locks
- Each service has its own database (database-per-service pattern)

---

## 4. CQRS Pattern

### What It Is
**Command Query Responsibility Segregation** separates read and write operations into different models, allowing independent optimization and scaling.

### Package
`com.ds.mdp.cqrs`

### Key Components
- `CommandHandler` - Processes write operations
- `QueryHandler` - Processes read operations
- `EventBus` - Synchronizes read model from write events
- `OrderReadModel` - Denormalized read-optimized model

### Architecture
```
Client → Command (Write) → Write Model → Event → Read Model
Client → Query (Read) → Read Model (denormalized, fast)
```

### Endpoints

**Commands (Write):**
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/cqrs/commands/orders` | Create order |
| PUT | `/api/cqrs/commands/orders/{id}/status?status=X` | Update status |

**Queries (Read):**
| Method | URL | Description |
|--------|-----|-------------|
| GET | `/api/cqrs/queries/orders/{id}` | Get order by ID |
| GET | `/api/cqrs/queries/orders/customer/{id}` | Get orders by customer |
| GET | `/api/cqrs/queries/orders/status/{status}` | Get orders by status |
| GET | `/api/cqrs/queries/orders` | Get all orders |

### Usage Example
```bash
# Command: Create order
curl -X POST http://localhost:8080/api/cqrs/commands/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": [{"productId": "P1", "productName": "Widget", "quantity": 3, "price": 25.00}]}'

# Query: Get all orders (from read model)
curl http://localhost:8080/api/cqrs/queries/orders
```

### Advantages
- **Independent scaling** - Scale reads and writes separately
- **Optimized models** - Read model denormalized for fast queries
- **Different storage** - Can use different databases for read/write
- **Simplified queries** - Read model tailored to specific views

### When to Use
- Read and write workloads are significantly different
- You need to scale reads independently from writes
- Complex domain models that are hard to query directly
- Multiple views of the same data are needed

---

## 5. Event Sourcing Pattern

### What It Is
Event Sourcing stores the state of an entity as a **sequence of immutable events** rather than the current state. Current state is derived by replaying events.

### Package
`com.ds.mdp.eventsourcing`

### Key Components
- `EventStore` - Persists domain events
- `DomainEvent` - Immutable event record
- `OrderAggregate` - Rebuilds state from events
- `EventSourcingService` - Business operations

### How It Works
```
Event 1: ORDER_CREATED {customerId: "C1", amount: 100}
Event 2: ORDER_STATUS_CHANGED {newStatus: "PAYMENT_COMPLETED"}
Event 3: ORDER_AMOUNT_UPDATED {newAmount: 120}

Current State = replay(Event 1 + Event 2 + Event 3)
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/event-sourcing/orders` | Create order (append event) |
| PUT | `/api/event-sourcing/orders/{id}/status?status=X` | Update status (append event) |
| PUT | `/api/event-sourcing/orders/{id}/amount?amount=X` | Update amount (append event) |
| GET | `/api/event-sourcing/orders/{id}` | Get current state (replay events) |
| GET | `/api/event-sourcing/orders/{id}/version/{v}` | Get state at version (temporal query) |
| GET | `/api/event-sourcing/orders/{id}/history` | Get complete event history |

### Usage Example
```bash
# Create order
curl -X POST http://localhost:8080/api/event-sourcing/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "totalAmount": 100.00}'

# Update status (note the orderId from previous response)
curl -X PUT "http://localhost:8080/api/event-sourcing/orders/{orderId}/status?status=PAYMENT_COMPLETED"

# View event history
curl http://localhost:8080/api/event-sourcing/orders/{orderId}/history

# Temporal query: state at version 1
curl http://localhost:8080/api/event-sourcing/orders/{orderId}/version/1
```

### Advantages
- **Complete audit trail** - Every change is recorded
- **Temporal queries** - Reconstruct state at any point in time
- **Event replay** - Debug by replaying events
- **Natural CQRS fit** - Events drive read model updates
- **Undo/Redo** - Reverse operations by compensating events

### When to Use
- Audit trail is a business requirement
- You need temporal queries (state at a point in time)
- Complex domain with many state transitions
- Event-driven architecture

---

## 6. Retry Pattern

### What It Is
The Retry pattern automatically **retries failed operations** that may succeed on subsequent attempts, handling transient failures gracefully.

### Package
`com.ds.mdp.retry`

### Key Components
- `RetryService` - Service with retry annotations
- `RetryController` - REST endpoints

### Configuration
```properties
resilience4j.retry.instances.orderService.maxAttempts=3
resilience4j.retry.instances.orderService.waitDuration=1s
resilience4j.retry.instances.orderService.enableExponentialBackoff=true
resilience4j.retry.instances.orderService.exponentialBackoffMultiplier=2
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/retry/call/{requestId}` | Call service with retry |
| POST | `/api/retry/configure?failUntilAttempt=N` | Configure failure count |
| POST | `/api/retry/reset` | Reset state |
| GET | `/api/retry/log` | View attempt log |

### Usage Example
```bash
# Call service (will retry on failure)
curl -X POST http://localhost:8080/api/retry/call/REQ-001

# Configure to fail 4 times (exceeds max retries, triggers fallback)
curl -X POST "http://localhost:8080/api/retry/configure?failUntilAttempt=4"

# Reset and try again
curl -X POST http://localhost:8080/api/retry/reset
curl -X POST http://localhost:8080/api/retry/call/REQ-002
```

### Advantages
- **Handles transient failures** - Network glitches, temporary overload
- **Exponential backoff** - Avoids overwhelming recovering services
- **Configurable** - Max attempts, wait duration, backoff strategy
- **Fallback support** - Graceful degradation when retries exhausted

### When to Use
- Calling services over unreliable networks
- Services that experience temporary unavailability
- Operations that are idempotent (safe to retry)

---

## 7. Bulkhead Pattern

### What It Is
The Bulkhead pattern **isolates service calls** into separate pools, preventing a slow or failing service from consuming all available resources.

### Package
`com.ds.mdp.bulkhead`

### Key Components
- `BulkheadService` - Service with bulkhead protection
- `BulkheadController` - REST endpoints

### Configuration
```properties
resilience4j.bulkhead.instances.orderService.maxConcurrentCalls=10
resilience4j.bulkhead.instances.orderService.maxWaitDuration=10ms
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/bulkhead/orders/{orderId}` | Process order (bulkhead protected) |
| GET | `/api/bulkhead/metrics` | View bulkhead metrics |
| POST | `/api/bulkhead/reset` | Reset metrics |

### Usage Example
```bash
# Process order (limited concurrent calls)
curl -X POST http://localhost:8080/api/bulkhead/orders/ORD-001

# Send many concurrent requests to see rejection
for i in {1..15}; do
  curl -X POST http://localhost:8080/api/bulkhead/orders/ORD-$i &
done

# Check metrics
curl http://localhost:8080/api/bulkhead/metrics
```

### Advantages
- **Failure isolation** - One slow service doesn't affect others
- **Resource protection** - Prevents thread/connection pool exhaustion
- **Predictable behavior** - Known capacity limits
- **Graceful degradation** - Rejects excess load with clear feedback

### When to Use
- Multiple downstream services with different reliability
- Need to protect shared resources (thread pools, connections)
- Services with variable response times

---

## 8. Service Registry / Discovery Pattern

### What It Is
The Service Registry maintains a **database of available service instances** and their network locations, enabling dynamic service discovery.

### Package
`com.ds.mdp.serviceregistry`

### Key Components
- `ServiceRegistry` - Central registry with round-robin load balancing
- `ServiceInstance` - Registered service metadata
- `ServiceRegistryController` - REST endpoints

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/service-registry/register` | Register a service |
| DELETE | `/api/service-registry/deregister/{id}` | Deregister a service |
| GET | `/api/service-registry/discover/{name}` | Discover all instances |
| GET | `/api/service-registry/discover-one/{name}` | Discover one (load balanced) |
| POST | `/api/service-registry/heartbeat/{id}` | Send heartbeat |
| GET | `/api/service-registry/services` | List all services |

### Usage Example
```bash
# Register service instances
curl -X POST http://localhost:8080/api/service-registry/register \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "order-service", "host": "10.0.1.1", "port": 8081}'

curl -X POST http://localhost:8080/api/service-registry/register \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "order-service", "host": "10.0.1.2", "port": 8081}'

# Discover instances (round-robin)
curl http://localhost:8080/api/service-registry/discover-one/order-service
curl http://localhost:8080/api/service-registry/discover-one/order-service

# List all services
curl http://localhost:8080/api/service-registry/services
```

### Advantages
- **Dynamic discovery** - No hardcoded service URLs
- **Load balancing** - Distribute traffic across instances
- **Health monitoring** - Automatic detection of failed instances
- **Elastic scaling** - New instances register automatically

### When to Use
- Microservices deployed across multiple hosts/containers
- Services scale dynamically (auto-scaling)
- Need to avoid hardcoded service locations

---

## 9. Strangler Fig Pattern

### What It Is
The Strangler Fig pattern enables **incremental migration** from a legacy monolithic system to microservices, routing traffic feature-by-feature.

### Package
`com.ds.mdp.stranglerfig`

### Key Components
- `StranglerFigRouter` - Routes between legacy and modern services
- `LegacyOrderService` - Simulates the old monolithic system
- `ModernOrderService` - The new microservice replacement

### Migration Flow
```
Phase 1: All traffic → Legacy
Phase 2: Feature A → Modern, Feature B → Legacy
Phase 3: All traffic → Modern
Phase 4: Decommission Legacy
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/strangler-fig/orders` | Create order (routed by migration status) |
| GET | `/api/strangler-fig/orders/{id}` | Get order (routed by migration status) |
| POST | `/api/strangler-fig/migrate/{feature}` | Migrate feature to modern |
| POST | `/api/strangler-fig/rollback/{feature}` | Rollback feature to legacy |
| GET | `/api/strangler-fig/status` | View migration status |

### Usage Example
```bash
# Check migration status
curl http://localhost:8080/api/strangler-fig/status

# Create order (routed to modern - already migrated)
curl -X POST http://localhost:8080/api/strangler-fig/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001"}'

# Get order (routed to legacy - not yet migrated)
curl http://localhost:8080/api/strangler-fig/orders/ORD-001

# Migrate getOrder feature
curl -X POST http://localhost:8080/api/strangler-fig/migrate/getOrder

# Now getOrder goes to modern service
curl http://localhost:8080/api/strangler-fig/orders/ORD-001

# Rollback if issues
curl -X POST http://localhost:8080/api/strangler-fig/rollback/getOrder
```

### Advantages
- **Zero-downtime migration** - No big-bang cutover
- **Incremental risk** - Migrate one feature at a time
- **Easy rollback** - Revert individual features instantly
- **Parallel validation** - Run both systems simultaneously

### When to Use
- Migrating from monolith to microservices
- Legacy system is too risky to replace all at once
- Need to maintain service availability during migration

---

## 10. Sidecar Pattern

### What It Is
The Sidecar pattern deploys **helper components alongside the main service** to handle cross-cutting concerns without modifying the service code.

### Package
`com.ds.mdp.sidecar`

### Key Components
- `SidecarService` - Main service with sidecar support
- `LoggingSidecar` - Structured logging
- `MetricsSidecar` - Operational metrics collection
- `ConfigSidecar` - Dynamic configuration management

### Architecture
```
┌─────────────────────────────────┐
│         Pod / Container         │
│  ┌──────────┐  ┌─────────────┐ │
│  │  Main    │  │   Sidecar   │ │
│  │ Service  │←→│  (Logging,  │ │
│  │          │  │   Metrics,  │ │
│  │          │  │   Config)   │ │
│  └──────────┘  └─────────────┘ │
└─────────────────────────────────┘
```

### Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/sidecar/process` | Process request with sidecars |
| GET | `/api/sidecar/logs` | Get sidecar logs |
| GET | `/api/sidecar/metrics` | Get sidecar metrics |
| GET | `/api/sidecar/config` | Get configuration |
| PUT | `/api/sidecar/config` | Update configuration |

### Usage Example
```bash
# Process request (sidecars handle logging, metrics, config)
curl -X POST http://localhost:8080/api/sidecar/process \
  -H "Content-Type: application/json" \
  -d '{"operation": "createOrder", "data": "test"}'

# View collected logs
curl http://localhost:8080/api/sidecar/logs

# View metrics
curl http://localhost:8080/api/sidecar/metrics

# Update configuration dynamically
curl -X PUT http://localhost:8080/api/sidecar/config \
  -H "Content-Type: application/json" \
  -d '{"timeout": "60s", "logLevel": "DEBUG"}'
```

### Advantages
- **Separation of concerns** - Business logic stays clean
- **Language agnostic** - Sidecar can be in any language
- **Independent deployment** - Update sidecar without touching service
- **Consistent infrastructure** - Same sidecars across all services

### When to Use
- Cross-cutting concerns (logging, monitoring, security)
- Service mesh implementations
- Legacy services that can't be modified
- Polyglot environments

---

## Pattern Comparison Matrix

| Pattern | Problem Solved | Complexity | When to Use |
|---------|---------------|------------|-------------|
| API Gateway | Multiple entry points | Medium | Always in production |
| Circuit Breaker | Cascading failures | Low | Remote service calls |
| Saga | Distributed transactions | High | Multi-service operations |
| CQRS | Read/Write scaling | Medium | High-read workloads |
| Event Sourcing | Audit & temporal queries | High | Compliance, debugging |
| Retry | Transient failures | Low | Network calls |
| Bulkhead | Resource exhaustion | Low | Multiple dependencies |
| Service Registry | Service location | Medium | Dynamic environments |
| Strangler Fig | Legacy migration | Medium | Monolith decomposition |
| Sidecar | Cross-cutting concerns | Medium | Service mesh, observability |

---

## Technology Stack

- **Java 17** - Language
- **Spring Boot 4.0.6** - Application framework
- **Resilience4j 2.2.0** - Circuit Breaker, Retry, Bulkhead, Rate Limiter
- **Spring AOP** - Aspect-oriented programming for annotations
- **Spring Actuator** - Health checks and metrics
- **Jackson** - JSON serialization

---

## Project Structure

```
src/main/java/com/ds/mdp/
├── MicroserviceDesignPatternsApplication.java
├── IndexController.java
├── common/
│   ├── model/          (Order, OrderItem, OrderStatus)
│   └── exception/      (ServiceException, GlobalExceptionHandler)
├── apigateway/         (API Gateway Pattern)
├── circuitbreaker/     (Circuit Breaker Pattern)
├── saga/               (Saga Pattern)
│   └── steps/          (Individual saga steps)
├── cqrs/               (CQRS Pattern)
│   ├── command/        (Write side)
│   ├── query/          (Read side)
│   └── event/          (Event synchronization)
├── eventsourcing/      (Event Sourcing Pattern)
├── retry/              (Retry Pattern)
├── bulkhead/           (Bulkhead Pattern)
├── serviceregistry/    (Service Registry Pattern)
├── stranglerfig/       (Strangler Fig Pattern)
└── sidecar/            (Sidecar Pattern)
```

---

## Quick Start Testing

After starting the application (`./gradlew bootRun`), test all patterns:

```bash
# 1. View all patterns
curl http://localhost:8080/api/patterns

# 2. API Gateway
curl -X POST http://localhost:8080/api/gateway/orders -H "X-API-Key: api-key-demo" -H "Content-Type: application/json" -d '{"customerId":"C1","items":[{"productId":"P1","productName":"Test","quantity":1,"price":10}]}'

# 3. Circuit Breaker
curl -X POST http://localhost:8080/api/circuit-breaker/orders -H "Content-Type: application/json" -d '{"customerId":"C1","items":[{"productId":"P1","productName":"Test","quantity":1,"price":10}]}'

# 4. Saga
curl -X POST http://localhost:8080/api/saga/orders -H "Content-Type: application/json" -d '{"customerId":"C1","items":[{"productId":"P1","productName":"Test","quantity":1,"price":10}]}'

# 5. CQRS
curl -X POST http://localhost:8080/api/cqrs/commands/orders -H "Content-Type: application/json" -d '{"customerId":"C1","items":[{"productId":"P1","productName":"Test","quantity":1,"price":10}]}'
curl http://localhost:8080/api/cqrs/queries/orders

# 6. Event Sourcing
curl -X POST http://localhost:8080/api/event-sourcing/orders -H "Content-Type: application/json" -d '{"customerId":"C1","totalAmount":100}'

# 7. Retry
curl -X POST http://localhost:8080/api/retry/call/test-001

# 8. Service Registry
curl -X POST http://localhost:8080/api/service-registry/register -H "Content-Type: application/json" -d '{"serviceName":"order-service","host":"localhost","port":8081}'

# 9. Strangler Fig
curl http://localhost:8080/api/strangler-fig/status

# 10. Sidecar
curl -X POST http://localhost:8080/api/sidecar/process -H "Content-Type: application/json" -d '{"operation":"test"}'
```
