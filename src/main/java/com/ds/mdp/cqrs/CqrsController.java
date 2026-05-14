package com.ds.mdp.cqrs;

import com.ds.mdp.common.model.Order;
import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.cqrs.command.CommandHandler;
import com.ds.mdp.cqrs.command.CreateOrderCommand;
import com.ds.mdp.cqrs.command.UpdateOrderStatusCommand;
import com.ds.mdp.cqrs.query.OrderReadModel;
import com.ds.mdp.cqrs.query.QueryHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller demonstrating the CQRS pattern.
 * Separates command (write) and query (read) endpoints.
 */
@RestController
@RequestMapping("/api/cqrs")
public class CqrsController {

    private final CommandHandler commandHandler;
    private final QueryHandler queryHandler;

    public CqrsController(CommandHandler commandHandler, QueryHandler queryHandler) {
        this.commandHandler = commandHandler;
        this.queryHandler = queryHandler;
    }

    // ==================== COMMAND ENDPOINTS (Write) ====================

    /**
     * Command: Create a new order.
     */
    @PostMapping("/commands/orders")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Order order) {
        CreateOrderCommand command = new CreateOrderCommand(order.getCustomerId(), order.getItems());
        Order created = commandHandler.handle(command);

        return ResponseEntity.ok(Map.of(
                "type", "COMMAND",
                "command", "CreateOrder",
                "orderId", created.getOrderId(),
                "status", created.getStatus().name()
        ));
    }

    /**
     * Command: Update order status.
     */
    @PutMapping("/commands/orders/{orderId}/status")
    public ResponseEntity<Map<String, Object>> updateOrderStatus(
            @PathVariable String orderId,
            @RequestParam OrderStatus status) {

        UpdateOrderStatusCommand command = new UpdateOrderStatusCommand(orderId, status);
        Order updated = commandHandler.handle(command);

        return ResponseEntity.ok(Map.of(
                "type", "COMMAND",
                "command", "UpdateOrderStatus",
                "orderId", updated.getOrderId(),
                "newStatus", updated.getStatus().name()
        ));
    }

    // ==================== QUERY ENDPOINTS (Read) ====================

    /**
     * Query: Get order by ID from read model.
     */
    @GetMapping("/queries/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable String orderId) {
        OrderReadModel order = queryHandler.getOrderById(orderId);
        if (order == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("type", "QUERY", "order", order));
    }

    /**
     * Query: Get all orders for a customer.
     */
    @GetMapping("/queries/orders/customer/{customerId}")
    public ResponseEntity<Map<String, Object>> getOrdersByCustomer(@PathVariable String customerId) {
        List<OrderReadModel> orders = queryHandler.getOrdersByCustomer(customerId);
        return ResponseEntity.ok(Map.of("type", "QUERY", "orders", orders, "count", orders.size()));
    }

    /**
     * Query: Get all orders with a specific status.
     */
    @GetMapping("/queries/orders/status/{status}")
    public ResponseEntity<Map<String, Object>> getOrdersByStatus(@PathVariable OrderStatus status) {
        List<OrderReadModel> orders = queryHandler.getOrdersByStatus(status);
        return ResponseEntity.ok(Map.of("type", "QUERY", "orders", orders, "count", orders.size()));
    }

    /**
     * Query: Get all orders.
     */
    @GetMapping("/queries/orders")
    public ResponseEntity<Map<String, Object>> getAllOrders() {
        List<OrderReadModel> orders = queryHandler.getAllOrders();
        return ResponseEntity.ok(Map.of("type", "QUERY", "orders", orders, "count", orders.size()));
    }
}
