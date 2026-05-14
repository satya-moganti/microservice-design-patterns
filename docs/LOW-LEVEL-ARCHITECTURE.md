# Low-Level Architecture Documentation

## Microservice Design Patterns - Detailed Component Design

---

## 1. API Gateway Pattern - Internal Design

### Component Diagram

```
ApiGatewayController
       |
       |--- AuthenticationFilter
       |         |--- VALID_API_KEYS (Set)
       |         |--- authenticate(apiKey) -> boolean
       |
       |--- RateLimiterFilter
       |         |--- buckets (Map: apiKey -> RateLimitBucket)
       |         |--- allowRequest(apiKey) -> boolean
       |         |--- RateLimitBucket
       |                  |--- requestCount (AtomicInteger)
       |                  |--- windowStart (volatile long)
       |                  |--- tryConsume() -> boolean
       |
       |--- RequestRouter
                 |--- orderStore (ConcurrentHashMap)
                 |--- routeOrderRequest(Order) -> Map
                 |--- routeOrderQuery(orderId) -> Map
                 |--- getServiceHealth() -> Map
```

### Internal Flow

```
Request arrives at ApiGatewayController
    |
    v
[1] AuthenticationFilter.authenticate(apiKey)
    |--- Check: apiKey != null and not blank
    |--- Check: VALID_API_KEYS.contains(apiKey)
    |--- Return: true/false
    |
    |--- If false: Return 401 Unauthorized
    |
    v
[2] RateLimiterFilter.allowRequest(apiKey)
    |--- Get or create RateLimitBucket for apiKey
    |--- Check: is current window expired? (60s window)
    |       |--- Yes: reset counter, update windowStart
    |--- Increment counter
    |--- Check: counter <= 60 (MAX_REQUESTS_PER_MINUTE)
    |--- Return: true/false
    |
    |--- If false: Return 429 Too Many Requests
    |
    v
[3] RequestRouter.routeOrderRequest(order)
    |--- Store order in orderStore
    |--- Build response map with orderId, status, timestamp
    |--- Return response
    |
    v
Return 200 OK with response body
```

### Key Design Decisions
- ConcurrentHashMap for thread-safe order storage
- AtomicInteger for lock-free rate limit counting
- Volatile windowStart for visibility across threads
- Sliding window algorithm (not token bucket) for simplicity

---

## 2. Circuit Breaker Pattern - State Machine Design

### State Transitions

```
                    +------------------+
                    |                  |
                    v                  |
             +-----------+            |
     +------>|  CLOSED   |------------+
     |       +-----------+       Success (stays CLOSED)
     |            |
     |            | Failure rate >= 50%
     |            | (within sliding window of 10 calls)
     |            v
     |       +-----------+
     |       |   OPEN    |-----> All calls short-circuited
     |       +-----------+       Fallback method invoked
     |            |
     |            | After 5 seconds (waitDurationInOpenState)
     |            v
     |       +-----------+
     +-------|HALF_OPEN  |-----> 3 test calls permitted
             +-----------+
                  |
                  |--- If test calls succeed: -> CLOSED
                  |--- If test calls fail:    -> OPEN
```

### Class Internals

```
CircuitBreakerOrderService
    |
    |--- callCount (AtomicInteger) - simulates failures
    |--- orderStore (ConcurrentHashMap)
    |
    |--- @CircuitBreaker(name="orderService", fallbackMethod="placeOrderFallback")
    |    placeOrder(Order order)
    |         |--- Increment callCount
    |         |--- If callCount % 3 == 0: throw ServiceException
    |         |--- Else: set status PAYMENT_COMPLETED, store order
    |
    |--- placeOrderFallback(Order order, Throwable t)
    |         |--- Set status PAYMENT_PENDING (degraded)
    |         |--- Store order for later retry
    |         |--- Log warning
    |
    |--- @CircuitBreaker(name="orderService", fallbackMethod="getOrderFallback")
    |    getOrder(String orderId)
    |
    |--- getOrderFallback(String orderId, Throwable t)
              |--- Return cached/stale data
```

### Configuration Parameters Explained

```
slidingWindowSize=10
    How many recent calls to evaluate for failure rate

minimumNumberOfCalls=5
    Minimum calls before circuit breaker can trip

failureRateThreshold=50
    Percentage of failures that trips the breaker (50% = 5 of 10)

waitDurationInOpenState=5s
    How long to stay OPEN before testing with HALF_OPEN

permittedNumberOfCallsInHalfOpenState=3
    How many test calls allowed in HALF_OPEN

automaticTransitionFromOpenToHalfOpenEnabled=true
    Auto-transition without waiting for a call
```

---

## 3. Saga Pattern - Orchestration Internals

### Orchestrator Algorithm

```
SagaOrchestrator<T>
    |--- sagaName (String)
    |--- steps (List<SagaStep<T>>) - ordered execution list
    |--- completedSteps (List<SagaStep<T>>) - tracks progress
    |
    |--- execute(T context):
    |       FOR each step in steps:
    |           TRY:
    |               success = step.execute(context)
    |               IF not success:
    |                   compensate(context)
    |                   RETURN SagaResult.failure(...)
    |               completedSteps.add(step)
    |           CATCH Exception:
    |               compensate(context)
    |               RETURN SagaResult.failure(...)
    |       RETURN SagaResult.success(...)
    |
    |--- compensate(T context):  [PRIVATE]
            FOR i = completedSteps.size()-1 DOWN TO 0:
                TRY:
                    completedSteps[i].compensate(context)
                CATCH Exception:
                    LOG error (manual intervention needed)
```

### Step Execution Detail

```
Step 1: ValidateOrderStep
    execute(context):
        |--- Check: items != null and not empty
        |--- Check: customerId != null and not blank
        |--- Set status: VALIDATED
        |--- Return: true/false
    compensate(context):
        |--- Set status: CANCELLED

Step 2: ProcessPaymentStep
    execute(context):
        |--- Check: totalAmount <= 10000 (limit)
        |--- Generate paymentId: "PAY-" + UUID
        |--- Set context.paymentId
        |--- Set status: PAYMENT_COMPLETED
        |--- Return: true/false
    compensate(context):
        |--- Refund payment (using context.paymentId)
        |--- Set status: COMPENSATED

Step 3: ReserveInventoryStep
    execute(context):
        |--- Check: inventoryAvailable flag
        |--- Generate reservationId: "INV-" + UUID
        |--- Set context.inventoryReservationId
        |--- Set status: INVENTORY_RESERVED
        |--- Return: true/false
    compensate(context):
        |--- Release reservation (using context.inventoryReservationId)

Step 4: InitiateShippingStep
    execute(context):
        |--- Generate shippingId: "SHIP-" + UUID
        |--- Set context.shippingId
        |--- Set status: SHIPPING_INITIATED
        |--- Return: true
    compensate(context):
        |--- Cancel shipment (using context.shippingId)
```

### Compensation Example (Failure at Step 3)

```
Execute Step 1: Validate Order    -> SUCCESS (added to completedSteps)
Execute Step 2: Process Payment   -> SUCCESS (added to completedSteps)
Execute Step 3: Reserve Inventory -> FAILURE (inventory unavailable)

Compensation triggered:
    Compensate Step 2: Refund Payment    -> Payment refunded
    Compensate Step 1: Cancel Order      -> Order cancelled

Final Result: SagaResult.failure("OrderSaga", "Reserve Inventory", "Items out of stock")
Final Order Status: COMPENSATED
```

---

## 4. CQRS Pattern - Read/Write Model Separation

### Write Side Architecture

```
CqrsController (POST/PUT endpoints)
    |
    v
CommandHandler
    |--- writeStore (ConcurrentHashMap<String, Order>)
    |--- eventBus (EventBus)
    |
    |--- handle(CreateOrderCommand):
    |       |--- Create Order from command data
    |       |--- Store in writeStore
    |       |--- Publish OrderCreatedEvent via eventBus
    |       |--- Return Order
    |
    |--- handle(UpdateOrderStatusCommand):
            |--- Lookup order in writeStore
            |--- Update status
            |--- Publish OrderStatusUpdatedEvent via eventBus
            |--- Return Order
```

### Read Side Architecture

```
CqrsController (GET endpoints)
    |
    v
QueryHandler
    |--- readStore (ConcurrentHashMap<String, OrderReadModel>)
    |
    |--- getOrderById(orderId) -> OrderReadModel
    |--- getOrdersByCustomer(customerId) -> List<OrderReadModel>
    |--- getOrdersByStatus(status) -> List<OrderReadModel>
    |--- getAllOrders() -> List<OrderReadModel>
    |
    |--- updateReadModel(OrderReadModel):  [Called by EventBus]
            |--- Put into readStore
```

### Event Synchronization Flow

```
CommandHandler                    EventBus                      QueryHandler
     |                              |                              |
     |-- publish(OrderCreatedEvent) |                              |
     |----------------------------->|                              |
     |                              |-- handleOrderCreated()       |
     |                              |   Create OrderReadModel:     |
     |                              |     orderId                  |
     |                              |     customerId               |
     |                              |     itemCount (computed)     |
     |                              |     totalAmount              |
     |                              |     status                   |
     |                              |     statusDescription        |
     |                              |     createdAt                |
     |                              |                              |
     |                              |-- updateReadModel(model) --->|
     |                              |                              |-- Store
```

### OrderReadModel vs Order (Write Model)

```
Order (Write Model - Normalized):       OrderReadModel (Read - Denormalized):
  - orderId                               - orderId
  - customerId                            - customerId
  - items (List<OrderItem>)               - itemCount (pre-computed)
  - totalAmount                           - totalAmount
  - status                                - status
  - createdAt                             - statusDescription (human-readable)
  - updatedAt                             - createdAt
                                          - lastUpdatedAt
```

---

## 5. Event Sourcing - Event Store Internals

### Storage Structure

```
EventStore
    |--- store: Map<String, List<DomainEvent>>
    |
    |    Key: aggregateId (e.g., "order-abc-123")
    |    Value: [DomainEvent_v1, DomainEvent_v2, DomainEvent_v3, ...]
    |
    |--- append(aggregateId, event):
    |       store.computeIfAbsent(aggregateId, k -> new ArrayList<>()).add(event)
    |
    |--- getEvents(aggregateId):
    |       return store.getOrDefault(aggregateId, emptyList)
    |
    |--- getEventsUpToVersion(aggregateId, version):
            return getEvents(aggregateId).stream()
                .filter(e -> e.getVersion() <= version)
                .collect(toList())
```

### DomainEvent Structure

```
DomainEvent
    |--- eventId: UUID (unique identifier)
    |--- aggregateId: String (which entity this belongs to)
    |--- eventType: String ("ORDER_CREATED", "ORDER_STATUS_CHANGED", etc.)
    |--- version: int (sequence number within aggregate)
    |--- data: Map<String, Object> (event payload - IMMUTABLE)
    |--- occurredAt: LocalDateTime (when it happened)
```

### Aggregate Rebuild Process

```
OrderAggregate.rebuild(List<DomainEvent> events):
    |
    |--- Create empty OrderAggregate (version=0)
    |
    |--- FOR each event in events (ordered by version):
    |       |
    |       |--- SWITCH event.eventType:
    |       |
    |       |--- "ORDER_CREATED":
    |       |       orderId = event.aggregateId
    |       |       customerId = event.data["customerId"]
    |       |       totalAmount = event.data["totalAmount"]
    |       |       status = CREATED
    |       |
    |       |--- "ORDER_STATUS_CHANGED":
    |       |       status = event.data["newStatus"]
    |       |
    |       |--- "ORDER_AMOUNT_UPDATED":
    |       |       totalAmount = event.data["newAmount"]
    |       |
    |       |--- Update version = event.version
    |
    |--- Return aggregate with final state

Example:
    Events for order-123:
        v1: ORDER_CREATED {customerId:"C1", totalAmount:"100"}
        v2: ORDER_STATUS_CHANGED {newStatus:"PAYMENT_COMPLETED"}
        v3: ORDER_AMOUNT_UPDATED {newAmount:"120"}

    Rebuild at v1: {status:CREATED, amount:100}
    Rebuild at v2: {status:PAYMENT_COMPLETED, amount:100}
    Rebuild at v3: {status:PAYMENT_COMPLETED, amount:120}  <- Current State
```

---

## 6. Retry Pattern - Execution Mechanics

### Retry Algorithm

```
RetryService.callExternalService(requestId):
    |
    |--- Resilience4j intercepts the call
    |
    |--- Attempt 1:
    |       |--- Execute method body
    |       |--- If SUCCESS: return result
    |       |--- If EXCEPTION: catch, wait 1s
    |
    |--- Attempt 2:
    |       |--- Execute method body
    |       |--- If SUCCESS: return result
    |       |--- If EXCEPTION: catch, wait 2s (1s * multiplier 2)
    |
    |--- Attempt 3 (final):
    |       |--- Execute method body
    |       |--- If SUCCESS: return result
    |       |--- If EXCEPTION: invoke fallback method
    |
    |--- callExternalServiceFallback(requestId, throwable):
            |--- Return degraded response
            |--- Log error with all attempt details
```

### Exponential Backoff Calculation

```
Wait Duration Formula:
    waitDuration = initialWait * (multiplier ^ (attemptNumber - 1))

With our config (waitDuration=1s, multiplier=2):
    Attempt 1 fails -> wait 1s  (1 * 2^0 = 1s)
    Attempt 2 fails -> wait 2s  (1 * 2^1 = 2s)
    Attempt 3 fails -> FALLBACK (max attempts reached)

Total max wait time: 3 seconds before fallback
```

---

## 7. Bulkhead Pattern - Semaphore Design

### Concurrency Control

```
BulkheadService.processOrder(orderId):
    |
    |--- Resilience4j Bulkhead intercepts:
    |       |--- Check: currentConcurrentCalls < maxConcurrentCalls (10)?
    |       |       |--- YES: acquire permit, proceed
    |       |       |--- NO: wait up to maxWaitDuration (10ms)
    |       |               |--- If permit available within 10ms: proceed
    |       |               |--- If timeout: invoke fallback
    |
    |--- Method executes (2s processing time):
    |       |--- Increment concurrentCalls counter
    |       |--- Process order (simulated delay)
    |       |--- Decrement concurrentCalls counter
    |       |--- Return result
    |
    |--- processOrderFallback(orderId, throwable):
            |--- Increment rejectedCalls counter
            |--- Return "service at capacity" message
```

### Concurrent Request Scenario

```
Time 0s:  Requests 1-10 arrive -> All acquire permits (10/10 slots used)
Time 0s:  Requests 11-15 arrive -> Wait 10ms for permit
Time 10ms: No permits freed -> Requests 11-15 REJECTED (fallback)
Time 2s:  Requests 1-10 complete -> 10 permits released
Time 2s:  New requests can proceed
```

---

## 8. Service Registry - Discovery Algorithm

### Round-Robin Load Balancing

```
ServiceRegistry.discoverOne(serviceName):
    |
    |--- Get all instances with matching serviceName
    |--- Filter: status == UP only
    |
    |--- If no instances: return null
    |
    |--- Round-robin selection:
    |       counter = roundRobinCounters.merge(serviceName, 0, (old,v) -> old+1)
    |       index = counter % instances.size()
    |       return instances[index]
    |
    |--- Example with 3 instances:
            Call 1: counter=0, index=0 -> Instance A
            Call 2: counter=1, index=1 -> Instance B
            Call 3: counter=2, index=2 -> Instance C
            Call 4: counter=3, index=0 -> Instance A (wraps around)
```

### Health Check Mechanism

```
Heartbeat Flow:
    Service Instance -> POST /heartbeat/{serviceId} -> Registry
        |--- Update lastHeartbeat = now()
        |--- Set status = UP

Eviction Check:
    Registry.evictUnhealthyInstances(timeoutSeconds=30):
        |--- threshold = now() - 30 seconds
        |--- FOR each instance in registry:
        |       IF instance.lastHeartbeat < threshold:
        |           instance.status = DOWN
        |           LOG warning
```

---

## 9. Strangler Fig - Routing Logic

### Feature Migration Router

```
StranglerFigRouter.route(feature, request):
    |
    |--- Check: migratedFeatures.contains(feature)?
    |       |
    |       |--- YES: Route to ModernOrderService
    |       |       |--- "createOrder" -> modernService.createOrder(request)
    |       |       |--- "getOrder" -> modernService.getOrder(orderId)
    |       |
    |       |--- NO: Route to LegacyOrderService
    |               |--- "createOrder" -> legacyService.createOrder(request)
    |               |--- "getOrder" -> legacyService.getOrder(orderId)
    |
    |--- Migration operations:
            migrateFeature(feature): migratedFeatures.add(feature)
            rollbackFeature(feature): migratedFeatures.remove(feature)
```

### Migration State Machine

```
Initial State:
    migratedFeatures = {"createOrder"}  (pre-configured)

    createOrder -> MODERN (fast, UUID-based IDs, event-driven)
    getOrder    -> LEGACY (slow, timestamp-based IDs, monolithic)

After migrateFeature("getOrder"):
    migratedFeatures = {"createOrder", "getOrder"}

    createOrder -> MODERN
    getOrder    -> MODERN

After rollbackFeature("createOrder"):
    migratedFeatures = {"getOrder"}

    createOrder -> LEGACY (rolled back due to issues)
    getOrder    -> MODERN
```

---

## 10. Sidecar Pattern - Processing Pipeline

### Request Processing with Sidecars

```
SidecarService.processWithSidecars(operation, payload):
    |
    |--- PRE-PROCESSING:
    |       |--- LoggingSidecar.logRequest(operation, payload)
    |       |       |--- Add to logEntries queue:
    |       |       |     {type:REQUEST, operation, timestamp, payloadSize}
    |       |
    |       |--- MetricsSidecar.recordRequest(operation)
    |               |--- requestCounts[operation]++
    |
    |--- MAIN PROCESSING:
    |       |--- Read config from ConfigSidecar
    |       |--- Execute business logic
    |       |--- Build result map
    |
    |--- POST-PROCESSING:
    |       |--- LoggingSidecar.logResponse(operation, result)
    |       |       |--- Add to logEntries queue:
    |       |       |     {type:RESPONSE, operation, timestamp, success}
    |       |
    |       |--- MetricsSidecar.recordResponse(operation, success)
    |               |--- successCounts[operation]++ (or failureCounts++)
    |
    |--- Return result
```

### Sidecar Data Structures

```
LoggingSidecar:
    logEntries: ConcurrentLinkedQueue<Map>
    (Thread-safe, non-blocking, FIFO order)

MetricsSidecar:
    requestCounts: HashMap<String, Integer>  {operation -> count}
    successCounts: HashMap<String, Integer>  {operation -> count}
    failureCounts: HashMap<String, Integer>  {operation -> count}

ConfigSidecar:
    config: HashMap<String, String>
    Initial values:
        "timeout" -> "30s"
        "retryCount" -> "3"
        "logLevel" -> "INFO"
        "featureFlag.newUI" -> "true"
    (Mutable - can be updated at runtime via PUT /api/sidecar/config)
```

---

## 11. Thread Safety Design

### Concurrency Mechanisms Used

| Pattern | Data Structure | Thread Safety Mechanism |
|---------|---------------|------------------------|
| API Gateway | orderStore | ConcurrentHashMap |
| API Gateway | rate limit counter | AtomicInteger + volatile |
| Circuit Breaker | orderStore | ConcurrentHashMap |
| Circuit Breaker | callCount | AtomicInteger |
| Saga | steps/completedSteps | Single-threaded execution |
| CQRS | writeStore, readStore | ConcurrentHashMap |
| Event Sourcing | store | ConcurrentHashMap |
| Retry | attemptCounter | AtomicInteger |
| Bulkhead | concurrent/total/rejected | AtomicInteger |
| Service Registry | registry | ConcurrentHashMap |
| Service Registry | roundRobinCounters | ConcurrentHashMap |
| Strangler Fig | migratedFeatures | ConcurrentHashMap.newKeySet() |
| Sidecar | logEntries | ConcurrentLinkedQueue |

---

## 12. Package Structure and Dependencies

```
com.ds.mdp
    |
    |--- MicroserviceDesignPatternsApplication.java
    |--- IndexController.java
    |
    |--- common/
    |       |--- model/ (Order, OrderItem, OrderStatus)
    |       |--- exception/ (ServiceException, GlobalExceptionHandler)
    |
    |--- apigateway/         [Depends on: common]
    |--- circuitbreaker/     [Depends on: common, resilience4j]
    |--- saga/               [Depends on: common]
    |       |--- steps/
    |--- cqrs/               [Depends on: common]
    |       |--- command/
    |       |--- query/
    |       |--- event/
    |--- eventsourcing/      [Depends on: common]
    |--- retry/              [Depends on: resilience4j]
    |--- bulkhead/           [Depends on: resilience4j]
    |--- serviceregistry/    [Depends on: none]
    |--- stranglerfig/       [Depends on: none]
    |--- sidecar/            [Depends on: none]
```
