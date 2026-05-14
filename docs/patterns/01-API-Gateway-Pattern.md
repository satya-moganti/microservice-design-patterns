# Pattern 1: API Gateway

## Overview

The API Gateway pattern provides a **single entry point** for all client requests to the microservice ecosystem. It acts as a reverse proxy that routes requests to appropriate backend services while handling cross-cutting concerns.

---

## Architecture Diagram

```
                    ┌──────────────────────────────────────────────────────────┐
                    │                    CLIENTS                                │
                    │   ┌─────────┐   ┌──────────┐   ┌───────────────────┐    │
                    │   │ Web App │   │Mobile App│   │ Third-Party APIs  │    │
                    │   └────┬────┘   └────┬─────┘   └────────┬──────────┘    │
                    └────────┼─────────────┼──────────────────┼───────────────┘
                             │             │                  │
                             └─────────────┼──────────────────┘
                                           │
                                           ▼
┌──────────────────────────────────────────────────────────────────────────────────────┐
│                              API GATEWAY (Port 8080)                                   │
│                                                                                      │
│  ┌─────────────────────────────────────────────────────────────────────────────────┐ │
│  │                         ApiGatewayController.java                                │ │
│  │                         /api/gateway/**                                          │ │
│  └─────────────────────────────────────────────────────────────────────────────────┘ │
│         │                           │                            │                    │
│         ▼                           ▼                            ▼                    │
│  ┌──────────────────┐   ┌────────────────────────┐   ┌──────────────────────┐       │
│  │ LAYER 1:         │   │ LAYER 2:               │   │ LAYER 3:             │       │
│  │ Authentication   │   │ Rate Limiting          │   │ Request Routing      │       │
│  │                  │   │                        │   │                      │       │
│  │ AuthFilter.java  │   │ RateLimiterFilter.java │   │ RequestRouter.java   │       │
│  │                  │   │                        │   │                      │       │
│  │ - Validate key   │   │ - 60 req/min/client    │   │ - Route to service   │       │
│  │ - Check against  │   │ - Sliding window       │   │ - Aggregate response │       │
│  │   allowed set    │   │ - Per-client buckets   │   │ - Health monitoring  │       │
│  │                  │   │                        │   │                      │       │
│  │ Result:          │   │ Result:                │   │ Result:              │       │
│  │ 401 or PASS      │   │ 429 or PASS            │   │ Route & respond      │       │
│  └──────────────────┘   └────────────────────────┘   └──────────┬───────────┘       │
│                                                                  │                    │
└──────────────────────────────────────────────────────────────────┼────────────────────┘
                                                                   │
                          ┌────────────────────────────────────────┼────────────┐
                          │                                        │            │
                          ▼                                        ▼            ▼
                 ┌─────────────────┐                 ┌──────────────────┐  ┌─────────┐
                 │  Order Service  │                 │ Payment Service  │  │Inventory│
                 │  (downstream)   │                 │  (downstream)    │  │ Service │
                 └─────────────────┘                 └──────────────────┘  └─────────┘
```

---

## Request Flow Diagram

```
CLIENT                    API GATEWAY                           DOWNSTREAM
  │                           │                                    │
  │  POST /api/gateway/orders │                                    │
  │  Header: X-API-Key: xxx   │                                    │
  │  Body: {order data}       │                                    │
  │──────────────────────────>│                                    │
  │                           │                                    │
  │                    ┌──────┴──────┐                             │
  │                    │ STEP 1:     │                             │
  │                    │ Authenticate│                             │
  │                    │             │                             │
  │                    │ apiKey in   │                             │
  │                    │ {"api-key-  │                             │
  │                    │  001",      │                             │
  │                    │  "api-key-  │                             │
  │                    │  002",      │                             │
  │                    │  "api-key-  │                             │
  │                    │  demo"}?    │                             │
  │                    └──────┬──────┘                             │
  │                           │ YES                                │
  │                    ┌──────┴──────┐                             │
  │                    │ STEP 2:     │                             │
  │                    │ Rate Limit  │                             │
  │                    │             │                             │
  │                    │ Bucket for  │                             │
  │                    │ this apiKey │                             │
  │                    │ < 60 req/m? │                             │
  │                    └──────┬──────┘                             │
  │                           │ YES                                │
  │                    ┌──────┴──────┐                             │
  │                    │ STEP 3:     │                             │
  │                    │ Route       │──────────────────────────── │
  │                    │ Request     │  Forward to Order Service   │
  │                    └──────┬──────┘                             │
  │                           │                                    │
  │                           │◄───────────────────────────────────│
  │                           │  Response from service             │
  │                           │                                    │
  │◄──────────────────────────│                                    │
  │  200 OK                   │                                    │
  │  {orderId, status, ...}   │                                    │
```

---

## Problem It Solves

In a microservice architecture, clients would need to know the location of every service and make multiple calls. This creates:
- Tight coupling between clients and services
- No centralized security enforcement
- No rate limiting or throttling
- Complex client-side logic
- Exposing internal service topology to external clients

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Controller | [`src/main/java/com/ds/mdp/apigateway/ApiGatewayController.java`](../../src/main/java/com/ds/mdp/apigateway/ApiGatewayController.java) | REST endpoints, orchestrates the pipeline |
| Auth Filter | [`src/main/java/com/ds/mdp/apigateway/AuthenticationFilter.java`](../../src/main/java/com/ds/mdp/apigateway/AuthenticationFilter.java) | API key validation |
| Rate Limiter | [`src/main/java/com/ds/mdp/apigateway/RateLimiterFilter.java`](../../src/main/java/com/ds/mdp/apigateway/RateLimiterFilter.java) | Sliding window rate limiting |
| Router | [`src/main/java/com/ds/mdp/apigateway/RequestRouter.java`](../../src/main/java/com/ds/mdp/apigateway/RequestRouter.java) | Routes to downstream services |

---

## Detailed Component Behavior

### AuthenticationFilter

```
authenticate(apiKey):
    │
    ├── apiKey == null or blank?
    │       └── YES → return false (log warning)
    │
    └── VALID_API_KEYS.contains(apiKey)?
            ├── YES → return true (log debug)
            └── NO  → return false (log warning)

Valid keys: "api-key-001", "api-key-002", "api-key-demo"
```

### RateLimiterFilter - Sliding Window Algorithm

```
allowRequest(apiKey):
    │
    ├── apiKey == null?
    │       └── return false
    │
    └── Get or create RateLimitBucket for this apiKey
            │
            └── bucket.tryConsume():
                    │
                    ├── Is window expired? (now - windowStart > 60,000ms)
                    │       └── YES → reset counter to 0, update windowStart
                    │
                    └── Increment counter
                        └── counter <= 60? → return true/false

Data structures:
    buckets: ConcurrentHashMap<String, RateLimitBucket>
    RateLimitBucket:
        requestCount: AtomicInteger (thread-safe counter)
        windowStart: volatile long (visible across threads)
```

### RequestRouter

```
routeOrderRequest(order):
    │
    ├── Store order in ConcurrentHashMap (orderStore)
    │
    └── Build response:
            orderId: order.getOrderId()
            status: order.getStatus().name()
            message: "Order routed and created successfully"
            timestamp: LocalDateTime.now()
            routedTo: "order-service"
```

---

## API Endpoints

| Method | URL | Headers | Response |
|--------|-----|---------|----------|
| POST | `/api/gateway/orders` | X-API-Key (required) | 200: order created, 401: unauthorized, 429: rate limited |
| GET | `/api/gateway/orders/{orderId}` | X-API-Key (required) | 200: order details |
| GET | `/api/gateway/health` | None | 200: gateway and service health |

---

## Testing with cURL

```bash
# 1. Health check (no auth needed)
curl http://localhost:8080/api/gateway/health

# 2. Create order (authenticated)
curl -X POST http://localhost:8080/api/gateway/orders \
  -H "Content-Type: application/json" \
  -H "X-API-Key: api-key-demo" \
  -d '{
    "customerId": "CUST-001",
    "items": [
      {"productId": "P1", "productName": "Widget", "quantity": 2, "price": 29.99}
    ]
  }'

# 3. Unauthorized request (no API key) → 401
curl -X POST http://localhost:8080/api/gateway/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId": "CUST-001", "items": []}'

# 4. Invalid API key → 401
curl -X POST http://localhost:8080/api/gateway/orders \
  -H "Content-Type: application/json" \
  -H "X-API-Key: invalid-key" \
  -d '{"customerId": "CUST-001", "items": []}'

# 5. Query order (use orderId from step 2 response)
curl http://localhost:8080/api/gateway/orders/{orderId} \
  -H "X-API-Key: api-key-demo"
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Single entry point | Clients only need one URL regardless of how many services exist |
| Centralized security | Authentication and authorization handled in one place |
| Rate limiting | Protects all backend services from overload |
| Request routing | Decouples clients from internal service topology |
| Protocol translation | Can convert between REST, gRPC, WebSocket |
| Response aggregation | Combine multiple service responses into one |
| Monitoring | Single point for logging, metrics, and tracing |

---

## Disadvantages

| Disadvantage | Mitigation |
|--------------|------------|
| Single point of failure | Deploy multiple instances behind load balancer |
| Added latency | Keep gateway logic lightweight, use caching |
| Bottleneck risk | Scale horizontally, use async processing |
| Complexity | Use proven solutions (Spring Cloud Gateway, Kong) |

---

## Production Implementations

| Technology | Type | Best For |
|-----------|------|----------|
| AWS API Gateway | Managed | Serverless, AWS-native |
| Kong | Open Source | Plugin ecosystem, high performance |
| Spring Cloud Gateway | Framework | Java/Spring ecosystem |
| NGINX | Reverse Proxy | High throughput, simple routing |
| Envoy | Service Mesh | Kubernetes, advanced traffic management |

---

## Related Patterns

- **Service Registry** (Pattern 8) - Gateway uses registry to discover services
- **Circuit Breaker** (Pattern 2) - Gateway can include circuit breakers for downstream calls
- **Rate Limiting** - Built into this gateway implementation
- **Sidecar** (Pattern 10) - Gateway can be implemented as a sidecar proxy
