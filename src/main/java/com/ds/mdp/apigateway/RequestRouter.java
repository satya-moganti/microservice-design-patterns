package com.ds.mdp.apigateway;

import com.ds.mdp.apigateway.downstream.InventoryService;
import com.ds.mdp.apigateway.downstream.NotificationService;
import com.ds.mdp.apigateway.downstream.OrderService;
import com.ds.mdp.apigateway.downstream.PaymentService;
import com.ds.mdp.common.model.Order;
import com.ds.mdp.common.model.OrderItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Request Router component of the API Gateway pattern.
 * Routes incoming requests to the appropriate downstream service.
 *
 * In production, these would be HTTP calls to separate microservices.
 * Here they are local service calls to demonstrate the routing concept.
 */
@Component
public class RequestRouter {

    private static final Logger log = LoggerFactory.getLogger(RequestRouter.class);

    private final OrderService orderService;
    private final PaymentService paymentService;
    private final InventoryService inventoryService;
    private final NotificationService notificationService;

    public RequestRouter(OrderService orderService,
                         PaymentService paymentService,
                         InventoryService inventoryService,
                         NotificationService notificationService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.inventoryService = inventoryService;
        this.notificationService = notificationService;
    }

    /**
     * Routes order creation requests to the Order Service.
     * Also coordinates with Inventory and Notification services.
     */
    public Map<String, Object> routeOrderRequest(Order order) {
        log.info("Routing order request to downstream services for customer: {}",
                order.getCustomerId());

        // Step 1: Route to Order Service
        Order createdOrder = orderService.createOrder(order);

        // Step 2: Check inventory availability via Inventory Service
        boolean allAvailable = true;
        if (order.getItems() != null) {
            for (OrderItem item : order.getItems()) {
                if (!inventoryService.checkAvailability(item.getProductId(), item.getQuantity())) {
                    allAvailable = false;
                    break;
                }
            }
        }

        // Step 3: Send notification via Notification Service
        NotificationService.Notification notification = notificationService
                .sendOrderConfirmation(createdOrder.getOrderId(), createdOrder.getCustomerId());

        // Build aggregated response
        Map<String, Object> response = new HashMap<>();
        response.put("orderId", createdOrder.getOrderId());
        response.put("status", createdOrder.getStatus().name());
        response.put("inventoryAvailable", allAvailable);
        response.put("notificationSent", notification.getNotificationId());
        response.put("message", "Order routed and created successfully");
        response.put("timestamp", LocalDateTime.now().toString());
        response.put("routedTo", Map.of(
                "orderService", "order-service",
                "inventoryService", "inventory-service",
                "notificationService", "notification-service"
        ));
        return response;
    }

    /**
     * Routes order query requests to the Order Service.
     */
    public Map<String, Object> routeOrderQuery(String orderId) {
        log.info("Routing order query to Order Service for orderId: {}", orderId);

        Optional<Order> orderOpt = orderService.getOrderById(orderId);
        Map<String, Object> response = new HashMap<>();

        if (orderOpt.isPresent()) {
            Order order = orderOpt.get();
            response.put("orderId", order.getOrderId());
            response.put("customerId", order.getCustomerId());
            response.put("status", order.getStatus().name());
            response.put("totalAmount", order.getTotalAmount());
            response.put("items", order.getItems());
            response.put("routedTo", "order-service");
        } else {
            response.put("error", "Order not found");
            response.put("orderId", orderId);
        }
        return response;
    }

    /**
     * Routes payment requests to the Payment Service.
     */
    public Map<String, Object> routePaymentRequest(String orderId, String customerId,
                                                    java.math.BigDecimal amount) {
        log.info("Routing payment request to Payment Service for order: {}", orderId);

        PaymentService.PaymentRecord payment = paymentService.processPayment(orderId, customerId, amount);

        Map<String, Object> response = new HashMap<>();
        response.put("paymentId", payment.getPaymentId());
        response.put("orderId", payment.getOrderId());
        response.put("status", payment.getStatus());
        response.put("amount", payment.getAmount());
        response.put("processedAt", payment.getProcessedAt().toString());
        response.put("routedTo", "payment-service");
        return response;
    }

    /**
     * Routes inventory check requests to the Inventory Service.
     */
    public Map<String, Object> routeInventoryCheck(String productId) {
        log.info("Routing inventory check to Inventory Service for product: {}", productId);

        int stockLevel = inventoryService.getStockLevel(productId);

        Map<String, Object> response = new HashMap<>();
        response.put("productId", productId);
        response.put("stockLevel", stockLevel);
        response.put("available", stockLevel > 0);
        response.put("routedTo", "inventory-service");
        return response;
    }

    /**
     * Returns health status of all downstream services.
     */
    public Map<String, String> getServiceHealth() {
        Map<String, String> health = new HashMap<>();
        health.put("order-service", "UP (orders: " + orderService.getOrderCount() + ")");
        health.put("payment-service", "UP");
        health.put("inventory-service", "UP");
        health.put("notification-service", "UP");
        return health;
    }
}
