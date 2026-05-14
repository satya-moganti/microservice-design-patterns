package com.ds.mdp.cqrs.event;

import com.ds.mdp.common.model.OrderStatus;

/**
 * Event published when an order's status is updated.
 */
public class OrderStatusUpdatedEvent extends Event {

    private final String orderId;
    private final OrderStatus previousStatus;
    private final OrderStatus newStatus;

    public OrderStatusUpdatedEvent(String orderId, OrderStatus previousStatus, OrderStatus newStatus) {
        super("ORDER_STATUS_UPDATED");
        this.orderId = orderId;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }

    public String getOrderId() { return orderId; }
    public OrderStatus getPreviousStatus() { return previousStatus; }
    public OrderStatus getNewStatus() { return newStatus; }
}
