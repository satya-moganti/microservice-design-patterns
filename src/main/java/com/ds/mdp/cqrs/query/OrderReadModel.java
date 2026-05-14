package com.ds.mdp.cqrs.query;

import com.ds.mdp.common.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Denormalized read model for Order queries.
 * Optimized for fast reads with pre-computed fields.
 */
public class OrderReadModel {

    private String orderId;
    private String customerId;
    private int itemCount;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private String statusDescription;
    private LocalDateTime createdAt;
    private LocalDateTime lastUpdatedAt;

    public OrderReadModel() {}

    // Getters and Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public int getItemCount() { return itemCount; }
    public void setItemCount(int itemCount) { this.itemCount = itemCount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) {
        this.status = status;
        this.statusDescription = getStatusDescription(status);
        this.lastUpdatedAt = LocalDateTime.now();
    }

    public String getStatusDescription() { return statusDescription; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(LocalDateTime lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }

    private String getStatusDescription(OrderStatus status) {
        return switch (status) {
            case CREATED -> "Order has been created and is awaiting processing";
            case VALIDATED -> "Order has been validated";
            case PAYMENT_PENDING -> "Payment is being processed";
            case PAYMENT_COMPLETED -> "Payment received successfully";
            case PAYMENT_FAILED -> "Payment processing failed";
            case INVENTORY_RESERVED -> "Items have been reserved in inventory";
            case INVENTORY_FAILED -> "Inventory reservation failed";
            case SHIPPING_INITIATED -> "Shipping has been initiated";
            case SHIPPED -> "Order has been shipped";
            case DELIVERED -> "Order has been delivered";
            case CANCELLED -> "Order has been cancelled";
            case COMPENSATED -> "Order has been compensated/rolled back";
        };
    }
}
