package com.ds.mdp.cqrs.command;

import com.ds.mdp.common.model.Order;
import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.cqrs.event.EventBus;
import com.ds.mdp.cqrs.event.OrderCreatedEvent;
import com.ds.mdp.cqrs.event.OrderStatusUpdatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PATTERN: CQRS - Command Side
 *
 * The Command Handler processes write operations (commands) and publishes
 * events to synchronize the read model.
 *
 * In CQRS:
 * - Commands modify state (write model)
 * - Queries read state (read model)
 * - Events synchronize the two models
 *
 * This separation allows independent scaling and optimization of reads vs writes.
 */
@Service
public class CommandHandler {

    private static final Logger log = LoggerFactory.getLogger(CommandHandler.class);

    private final Map<String, Order> writeStore = new ConcurrentHashMap<>();
    private final EventBus eventBus;

    public CommandHandler(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    /**
     * Handles the CreateOrderCommand.
     * Creates the order in the write store and publishes an event.
     */
    public Order handle(CreateOrderCommand command) {
        log.info("CQRS Command: Creating order for customer: {}", command.getCustomerId());

        Order order = new Order(command.getCustomerId(), command.getItems());
        writeStore.put(order.getOrderId(), order);

        // Publish event to sync read model
        eventBus.publish(new OrderCreatedEvent(order));

        log.info("CQRS Command: Order created: {}", order.getOrderId());
        return order;
    }

    /**
     * Handles the UpdateOrderStatusCommand.
     * Updates the order status and publishes an event.
     */
    public Order handle(UpdateOrderStatusCommand command) {
        log.info("CQRS Command: Updating order {} to status: {}",
                command.getOrderId(), command.getNewStatus());

        Order order = writeStore.get(command.getOrderId());
        if (order == null) {
            throw new IllegalArgumentException("Order not found: " + command.getOrderId());
        }

        OrderStatus previousStatus = order.getStatus();
        order.setStatus(command.getNewStatus());

        // Publish event to sync read model
        eventBus.publish(new OrderStatusUpdatedEvent(
                order.getOrderId(), previousStatus, command.getNewStatus()));

        log.info("CQRS Command: Order {} status updated from {} to {}",
                order.getOrderId(), previousStatus, command.getNewStatus());
        return order;
    }
}
