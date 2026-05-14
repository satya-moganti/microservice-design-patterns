package com.ds.mdp.common.model;

/**
 * Enum representing the lifecycle states of an Order.
 */
public enum OrderStatus {
    CREATED,
    VALIDATED,
    PAYMENT_PENDING,
    PAYMENT_COMPLETED,
    PAYMENT_FAILED,
    INVENTORY_RESERVED,
    INVENTORY_FAILED,
    SHIPPING_INITIATED,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    COMPENSATED
}
