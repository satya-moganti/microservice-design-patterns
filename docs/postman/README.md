# Postman Collection - Microservice Design Patterns

## How to Import

1. Open Postman
2. Click **Import** (top-left)
3. Select the file: `Microservice-Design-Patterns.postman_collection.json`
4. The collection will appear in your sidebar

## Variables

The collection uses these variables (pre-configured):

| Variable | Default Value | Description |
|----------|--------------|-------------|
| `baseUrl` | `http://localhost:8080` | Application base URL |
| `apiKey` | `api-key-demo` | API key for gateway authentication |
| `orderId` | (empty) | Set after creating an order |
| `serviceId` | (empty) | Set after registering a service |

## How to Use

1. Start the application: `./gradlew bootRun`
2. Import the collection into Postman
3. Run requests in order within each folder

### Testing Flow

**Recommended order:**

1. **00 - Index** - Verify app is running
2. **01 - API Gateway** - Test auth and rate limiting
3. **02 - Circuit Breaker** - Call multiple times to see state changes
4. **03 - Saga** - Test success path, then toggle inventory for failure
5. **04 - CQRS** - Create orders (commands), then query (queries)
6. **05 - Event Sourcing** - Create, update, then view history
7. **06 - Retry** - Configure failures, observe retry behavior
8. **07 - Bulkhead** - Send concurrent requests
9. **08 - Service Registry** - Register instances, discover them
10. **09 - Strangler Fig** - Check status, migrate, rollback
11. **10 - Sidecar** - Process requests, view logs and metrics

### Tips

- After creating an order, copy the `orderId` from the response and set it in the collection variables
- For Circuit Breaker, call "Place Order" 5+ times rapidly to trip the breaker
- For Bulkhead, use Postman Runner to send concurrent requests
- For Saga failure, toggle inventory OFF first, then create an order

## Collection Structure

```
Microservice Design Patterns/
  |-- 00 - Index & Patterns List (2 requests)
  |-- 01 - API Gateway Pattern (4 requests)
  |-- 02 - Circuit Breaker Pattern (3 requests)
  |-- 03 - Saga Pattern (5 requests)
  |-- 04 - CQRS Pattern (6 requests)
  |-- 05 - Event Sourcing Pattern (7 requests)
  |-- 06 - Retry Pattern (5 requests)
  |-- 07 - Bulkhead Pattern (3 requests)
  |-- 08 - Service Registry Pattern (8 requests)
  |-- 09 - Strangler Fig Pattern (5 requests)
  |-- 10 - Sidecar Pattern (5 requests)
```

Total: **53 requests** covering all 10 patterns
