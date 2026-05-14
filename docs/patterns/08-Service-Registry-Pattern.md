# Pattern 8: Service Registry / Discovery

## Overview

The Service Registry maintains a **database of available service instances** and their network locations, enabling dynamic service discovery and load balancing without hardcoded URLs.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                      SERVICE REGISTRY ARCHITECTURE                                    │
│                                                                                     │
│  ┌─────────────────────────────────────────────────────────────────────────────┐    │
│  │                    SERVICE REGISTRY (ServiceRegistry.java)                    │    │
│  │                                                                             │    │
│  │  Registry Store: ConcurrentHashMap<serviceId, ServiceInstance>               │    │
│  │  ┌─────────────────────────────────────────────────────────────────────┐    │    │
│  │  │ serviceId          │ name           │ host      │ port │ status    │    │    │
│  │  ├────────────────────┼────────────────┼───────────┼──────┼───────────┤    │    │
│  │  │ order-svc-a1b2     │ order-service  │ 10.0.1.1  │ 8081 │ UP        │    │    │
│  │  │ order-svc-c3d4     │ order-service  │ 10.0.1.2  │ 8081 │ UP        │    │    │
│  │  │ order-svc-e5f6     │ order-service  │ 10.0.1.3  │ 8081 │ DOWN      │    │    │
│  │  │ payment-svc-g7h8   │ payment-service│ 10.0.2.1  │ 8082 │ UP        │    │    │
│  │  └─────────────────────────────────────────────────────────────────────┘    │    │
│  │                                                                             │    │
│  │  Load Balancer: Round-Robin (roundRobinCounters per serviceName)             │    │
│  │  Health Monitor: Heartbeat-based (evicts after timeout)                     │    │
│  └─────────────────────────────────────────────────────────────────────────────┘    │
│         ▲              ▲              │              │                               │
│         │              │              │              │                               │
│    Register       Heartbeat      Discover       Discover                            │
│    (startup)     (every 30s)    (all UP)      (one, LB)                            │
│         │              │              │              │                               │
│         │              │              ▼              ▼                               │
│  ┌──────┴──────┐ ┌────┴────┐  ┌──────────┐  ┌──────────┐                          │
│  │ Service     │ │ Service │  │  Client  │  │  Client  │                          │
│  │ Instance    │ │Instance │  │  (API    │  │  (Load   │                          │
│  │ (on start)  │ │(running)│  │  Gateway)│  │  Balanced)│                          │
│  └─────────────┘ └─────────┘  └──────────┘  └──────────┘                          │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Round-Robin Discovery

```
discoverOne("order-service"):
    │
    ├── Get all instances where serviceName == "order-service"
    │       → [order-svc-a1b2 (UP), order-svc-c3d4 (UP), order-svc-e5f6 (DOWN)]
    │
    ├── Filter: status == UP only
    │       → [order-svc-a1b2, order-svc-c3d4]  (2 healthy instances)
    │
    ├── Round-robin selection:
    │       counter = roundRobinCounters.merge("order-service", 0, (old,v) -> old+1)
    │       index = counter % 2
    │
    │       Call 1: counter=0, index=0 → order-svc-a1b2 (10.0.1.1:8081)
    │       Call 2: counter=1, index=1 → order-svc-c3d4 (10.0.1.2:8081)
    │       Call 3: counter=2, index=0 → order-svc-a1b2 (wraps around)
    │       Call 4: counter=3, index=1 → order-svc-c3d4
    │
    └── Return selected ServiceInstance with baseUrl
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Registry | [`src/main/java/com/ds/mdp/serviceregistry/ServiceRegistry.java`](../../src/main/java/com/ds/mdp/serviceregistry/ServiceRegistry.java) | Central registry with LB and health |
| Instance | [`src/main/java/com/ds/mdp/serviceregistry/ServiceInstance.java`](../../src/main/java/com/ds/mdp/serviceregistry/ServiceInstance.java) | Service instance data model |
| Controller | [`src/main/java/com/ds/mdp/serviceregistry/ServiceRegistryController.java`](../../src/main/java/com/ds/mdp/serviceregistry/ServiceRegistryController.java) | REST endpoints |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/service-registry/register` | Register a service instance |
| DELETE | `/api/service-registry/deregister/{serviceId}` | Deregister instance |
| GET | `/api/service-registry/discover/{serviceName}` | Discover all healthy instances |
| GET | `/api/service-registry/discover-one/{serviceName}` | Discover one (round-robin) |
| POST | `/api/service-registry/heartbeat/{serviceId}` | Send heartbeat |
| GET | `/api/service-registry/services` | List all registered services |

---

## Testing with cURL

```bash
# Register instances
curl -X POST http://localhost:8080/api/service-registry/register \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "order-service", "host": "10.0.1.1", "port": 8081}'

curl -X POST http://localhost:8080/api/service-registry/register \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "order-service", "host": "10.0.1.2", "port": 8081}'

# Discover one (call multiple times to see round-robin)
curl http://localhost:8080/api/service-registry/discover-one/order-service
curl http://localhost:8080/api/service-registry/discover-one/order-service

# List all
curl http://localhost:8080/api/service-registry/services
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Dynamic discovery | No hardcoded URLs; services found at runtime |
| Load balancing | Distribute traffic across healthy instances |
| Health monitoring | Automatic detection and eviction of failed instances |
| Elastic scaling | New instances register automatically on startup |

---

## Related Patterns

- **API Gateway** (Pattern 1) - Gateway uses registry to find downstream services
- **Circuit Breaker** (Pattern 2) - Remove instance from rotation when circuit opens
- **Sidecar** (Pattern 10) - Sidecar proxy handles service discovery transparently
