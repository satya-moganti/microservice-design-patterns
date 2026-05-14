package com.ds.mdp.cqrs.event;

import com.ds.mdp.common.model.Order;

/**
 * Event published when a new order is created.
 */
public class OrderCreatedEvent extends Event {

    private final Order order;

    public OrderCreatedEvent(Order order) {
        super("ORDER_CREATED");
        this.order = order;
    }

    public Order getOrder() { return order; }
}
