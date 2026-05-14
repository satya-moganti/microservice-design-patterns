package com.ds.mdp.cqrs.command;

import com.ds.mdp.common.model.OrderStatus;

/**
 * Command to update the status of an existing order.
 */
public class UpdateOrderStatusCommand extends Command {

    private final String orderId;
    private final OrderStatus newStatus;

    public UpdateOrderStatusCommand(String orderId, OrderStatus newStatus) {
        super();
        this.orderId = orderId;
        this.newStatus = newStatus;
    }

    public String getOrderId() { return orderId; }
    public OrderStatus getNewStatus() { return newStatus; }
}
