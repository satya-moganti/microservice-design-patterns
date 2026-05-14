package com.ds.mdp.cqrs.command;

import com.ds.mdp.common.model.OrderItem;

import java.util.List;

/**
 * Command to create a new order.
 */
public class CreateOrderCommand extends Command {

    private final String customerId;
    private final List<OrderItem> items;

    public CreateOrderCommand(String customerId, List<OrderItem> items) {
        super();
        this.customerId = customerId;
        this.items = items;
    }

    public String getCustomerId() { return customerId; }
    public List<OrderItem> getItems() { return items; }
}
