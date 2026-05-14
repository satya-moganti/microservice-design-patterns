package com.ds.mdp.saga;

import com.ds.mdp.common.model.Order;

import java.util.HashMap;
import java.util.Map;

/**
 * Context object shared across all steps in the Order Saga.
 * Carries the order data and metadata needed by each step.
 */
public class SagaContext {

    private Order order;
    private String paymentId;
    private String inventoryReservationId;
    private String shippingId;
    private final Map<String, Object> metadata = new HashMap<>();

    public SagaContext(Order order) {
        this.order = order;
    }

    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }

    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }

    public String getInventoryReservationId() { return inventoryReservationId; }
    public void setInventoryReservationId(String inventoryReservationId) {
        this.inventoryReservationId = inventoryReservationId;
    }

    public String getShippingId() { return shippingId; }
    public void setShippingId(String shippingId) { this.shippingId = shippingId; }

    public void addMetadata(String key, Object value) { metadata.put(key, value); }
    public Object getMetadata(String key) { return metadata.get(key); }
}
