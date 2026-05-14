# Pattern 10: Sidecar

## Overview

The Sidecar pattern deploys **helper components alongside the main service** to handle cross-cutting concerns (logging, metrics, configuration) without modifying the service's business logic.

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                           SIDECAR PATTERN ARCHITECTURE                                │
│                                                                                     │
│  ┌─────────────────────────────────────────────────────────────────────────────┐    │
│  │                        SERVICE POD / CONTAINER GROUP                         │    │
│  │                                                                             │    │
│  │  ┌─────────────────────────────┐    ┌─────────────────────────────────────┐ │    │
│  │  │     MAIN SERVICE            │    │          SIDECARS                    │ │    │
│  │  │     (Business Logic)        │    │                                     │ │    │
│  │  │                             │    │  ┌───────────────────────────────┐  │ │    │
│  │  │  processWithSidecars():     │    │  │  LOGGING SIDECAR              │  │ │    │
│  │  │    1. Pre-process           │◀──▶│  │  (LoggingSidecar)             │  │ │    │
│  │  │    2. Execute business      │    │  │                               │  │ │    │
│  │  │       logic                 │    │  │  - logRequest(op, payload)    │  │ │    │
│  │  │    3. Post-process          │    │  │  - logResponse(op, result)    │  │ │    │
│  │  │                             │    │  │  - getLogs() → Queue<Map>     │  │ │    │
│  │  │                             │    │  └───────────────────────────────┘  │ │    │
│  │  │                             │    │                                     │ │    │
│  │  │                             │    │  ┌───────────────────────────────┐  │ │    │
│  │  │                             │◀──▶│  │  METRICS SIDECAR              │  │ │    │
│  │  │                             │    │  │  (MetricsSidecar)             │  │ │    │
│  │  │                             │    │  │                               │  │ │    │
│  │  │                             │    │  │  - recordRequest(operation)   │  │ │    │
│  │  │                             │    │  │  - recordResponse(op, ok)     │  │ │    │
│  │  │                             │    │  │  - getMetrics() → counts      │  │ │    │
│  │  │                             │    │  └───────────────────────────────┘  │ │    │
│  │  │                             │    │                                     │ │    │
│  │  │                             │    │  ┌───────────────────────────────┐  │ │    │
│  │  │                             │◀──▶│  │  CONFIG SIDECAR               │  │ │    │
│  │  │                             │    │  │  (ConfigSidecar)              │  │ │    │
│  │  │                             │    │  │                               │  │ │    │
│  │  │                             │    │  │  - getConfig() → Map          │  │ │    │
│  │  │                             │    │  │  - updateConfig(key, val)     │  │ │    │
│  │  │                             │    │  │  - getConfigValue(key)        │  │ │    │
│  │  └─────────────────────────────┘    │  └───────────────────────────────┘  │ │    │
│  │                                     │                                     │ │    │
│  │                                     └─────────────────────────────────────┘ │    │
│  └─────────────────────────────────────────────────────────────────────────────┘    │
│                                                                                     │
│  External Infrastructure:                                                           │
│  ┌──────────────┐  ┌──────────────────┐  ┌─────────────────────┐                   │
│  │ Log Backend  │  │ Metrics Backend  │  │ Config Store        │                   │
│  │ (ELK/CW)    │  │ (Prometheus/CW)  │  │ (Consul/Param Store)│                   │
│  └──────────────┘  └──────────────────┘  └─────────────────────┘                   │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## Flow Diagram - Request Processing Pipeline

```
POST /api/sidecar/process {operation: "createOrder", customerId: "C1"}
    │
    ▼
SidecarService.processWithSidecars("createOrder", payload)
    │
    │  ┌─── PRE-PROCESSING ───────────────────────────────────────┐
    │  │                                                          │
    │  │  LoggingSidecar.logRequest("createOrder", payload)       │
    │  │      → logEntries.add({                                  │
    │  │            type: "REQUEST",                              │
    │  │            operation: "createOrder",                     │
    │  │            timestamp: "2024-01-01T10:00:00",            │
    │  │            payloadSize: 2                                │
    │  │        })                                                │
    │  │                                                          │
    │  │  MetricsSidecar.recordRequest("createOrder")             │
    │  │      → requestCounts["createOrder"]++  (now: 1)          │
    │  │                                                          │
    │  └──────────────────────────────────────────────────────────┘
    │
    │  ┌─── MAIN PROCESSING ──────────────────────────────────────┐
    │  │                                                          │
    │  │  config = ConfigSidecar.getConfig()                      │
    │  │      → {timeout: "30s", retryCount: "3", ...}            │
    │  │                                                          │
    │  │  result = {                                              │
    │  │      operation: "createOrder",                           │
    │  │      processed: true,                                    │
    │  │      timestamp: "2024-01-01T10:00:00",                  │
    │  │      config: {timeout: "30s", ...}                       │
    │  │  }                                                       │
    │  │                                                          │
    │  └──────────────────────────────────────────────────────────┘
    │
    │  ┌─── POST-PROCESSING ──────────────────────────────────────┐
    │  │                                                          │
    │  │  LoggingSidecar.logResponse("createOrder", result)       │
    │  │      → logEntries.add({                                  │
    │  │            type: "RESPONSE",                             │
    │  │            operation: "createOrder",                     │
    │  │            timestamp: "2024-01-01T10:00:00",            │
    │  │            success: true                                  │
    │  │        })                                                │
    │  │                                                          │
    │  │  MetricsSidecar.recordResponse("createOrder", true)      │
    │  │      → successCounts["createOrder"]++  (now: 1)          │
    │  │                                                          │
    │  └──────────────────────────────────────────────────────────┘
    │
    ▼
Return result to client
```

---

## Source Code Reference

| File | Path | Purpose |
|------|------|---------|
| Service | [`src/main/java/com/ds/mdp/sidecar/SidecarService.java`](../../src/main/java/com/ds/mdp/sidecar/SidecarService.java) | Main service + inner sidecar classes |
| Controller | [`src/main/java/com/ds/mdp/sidecar/SidecarController.java`](../../src/main/java/com/ds/mdp/sidecar/SidecarController.java) | REST endpoints |

### Inner Classes in SidecarService.java

| Inner Class | Data Structure | Purpose |
|-------------|---------------|---------|
| `LoggingSidecar` | `ConcurrentLinkedQueue<Map>` | Thread-safe structured log capture |
| `MetricsSidecar` | `HashMap<String, Integer>` (x3) | Request/success/failure counts per operation |
| `ConfigSidecar` | `HashMap<String, String>` | Dynamic configuration (hot-reloadable) |

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| POST | `/api/sidecar/process` | Process request with all sidecars |
| GET | `/api/sidecar/logs` | Get structured logs |
| GET | `/api/sidecar/metrics` | Get operation metrics |
| GET | `/api/sidecar/config` | Get current configuration |
| PUT | `/api/sidecar/config` | Update configuration dynamically |

---

## Testing with cURL

```bash
# Process multiple requests
curl -X POST http://localhost:8080/api/sidecar/process \
  -H "Content-Type: application/json" \
  -d '{"operation": "createOrder", "customerId": "C1"}'

curl -X POST http://localhost:8080/api/sidecar/process \
  -H "Content-Type: application/json" \
  -d '{"operation": "getOrder", "orderId": "ORD-001"}'

# View logs (shows all request/response entries)
curl http://localhost:8080/api/sidecar/logs

# View metrics (counts per operation)
curl http://localhost:8080/api/sidecar/metrics

# View config
curl http://localhost:8080/api/sidecar/config

# Update config dynamically (no restart needed)
curl -X PUT http://localhost:8080/api/sidecar/config \
  -H "Content-Type: application/json" \
  -d '{"timeout": "60s", "logLevel": "DEBUG", "featureFlag.newUI": "false"}'
```

---

## Advantages

| Advantage | Explanation |
|-----------|-------------|
| Separation of concerns | Business logic stays clean and focused |
| Language agnostic | Sidecar can be in any language |
| Independent deployment | Update sidecar without touching service |
| Consistent infrastructure | Same sidecars across all services |
| Reusability | One sidecar implementation for all services |
| Hot configuration | Update config without restart |

---

## Real-World Implementations

| Tool | Purpose | Provider |
|------|---------|----------|
| Envoy Proxy | Service mesh traffic management | CNCF/Lyft |
| Istio | Service mesh (uses Envoy as sidecar) | Google/IBM |
| AWS App Mesh | Service mesh for AWS | AWS |
| Fluentd/Fluent Bit | Log collection sidecar | CNCF |
| Vault Agent | Secrets management sidecar | HashiCorp |

---

## Related Patterns

- **API Gateway** (Pattern 1) - Gateway handles similar concerns at the edge
- **Service Registry** (Pattern 8) - Sidecar can handle service discovery
- **Circuit Breaker** (Pattern 2) - Sidecar proxy can implement circuit breaking
- **Strangler Fig** (Pattern 9) - Sidecar can route between legacy and modern
