package com.ds.mdp.apigateway.downstream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Downstream Inventory Service.
 * In production, this would be a separate microservice managing product inventory.
 * The API Gateway routes inventory-related requests to this service.
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    // Simulated inventory: productId -> available quantity
    private final Map<String, Integer> inventory = new ConcurrentHashMap<>(Map.of(
            "P1", 100,
            "P2", 50,
            "P3", 25,
            "P4", 200,
            "P5", 0
    ));

    // Reservations: reservationId -> ReservationRecord
    private final Map<String, ReservationRecord> reservations = new ConcurrentHashMap<>();

    /**
     * Checks if a product has sufficient stock.
     */
    public boolean checkAvailability(String productId, int quantity) {
        log.info("[InventoryService] Checking availability: product={}, qty={}", productId, quantity);
        Integer available = inventory.get(productId);
        boolean isAvailable = available != null && available >= quantity;
        log.info("[InventoryService] Product {} availability: {} (requested: {})",
                productId, available, quantity);
        return isAvailable;
    }

    /**
     * Reserves inventory for an order.
     */
    public ReservationRecord reserveInventory(String orderId, String productId, int quantity) {
        log.info("[InventoryService] Reserving inventory: order={}, product={}, qty={}",
                orderId, productId, quantity);

        Integer available = inventory.get(productId);
        if (available == null || available < quantity) {
            log.warn("[InventoryService] Insufficient stock for product: {}", productId);
            return new ReservationRecord(orderId, productId, quantity, "FAILED", "Insufficient stock");
        }

        // Deduct from available inventory
        inventory.put(productId, available - quantity);

        String reservationId = "RES-" + System.currentTimeMillis();
        ReservationRecord record = new ReservationRecord(reservationId, orderId, productId, quantity, "RESERVED");
        reservations.put(reservationId, record);

        log.info("[InventoryService] Inventory reserved: {}", reservationId);
        return record;
    }

    /**
     * Releases a previously made reservation (compensation).
     */
    public ReservationRecord releaseReservation(String reservationId) {
        log.info("[InventoryService] Releasing reservation: {}", reservationId);

        ReservationRecord record = reservations.get(reservationId);
        if (record == null) {
            throw new IllegalArgumentException("Reservation not found: " + reservationId);
        }

        // Return stock to inventory
        inventory.merge(record.getProductId(), record.getQuantity(), Integer::sum);
        reservations.remove(reservationId);

        log.info("[InventoryService] Reservation released: {}", reservationId);
        return new ReservationRecord(reservationId, record.getOrderId(),
                record.getProductId(), record.getQuantity(), "RELEASED");
    }

    /**
     * Gets current stock level for a product.
     */
    public int getStockLevel(String productId) {
        return inventory.getOrDefault(productId, 0);
    }

    /**
     * Gets all inventory levels.
     */
    public Map<String, Integer> getAllInventory() {
        return Map.copyOf(inventory);
    }

    /**
     * Reservation record model.
     */
    public static class ReservationRecord {
        private final String reservationId;
        private final String orderId;
        private final String productId;
        private final int quantity;
        private final String status;
        private final String reason;

        public ReservationRecord(String orderId, String productId, int quantity,
                                 String status, String reason) {
            this.reservationId = "RES-" + System.currentTimeMillis();
            this.orderId = orderId;
            this.productId = productId;
            this.quantity = quantity;
            this.status = status;
            this.reason = reason;
        }

        public ReservationRecord(String reservationId, String orderId, String productId,
                                 int quantity, String status) {
            this.reservationId = reservationId;
            this.orderId = orderId;
            this.productId = productId;
            this.quantity = quantity;
            this.status = status;
            this.reason = null;
        }

        public String getReservationId() { return reservationId; }
        public String getOrderId() { return orderId; }
        public String getProductId() { return productId; }
        public int getQuantity() { return quantity; }
        public String getStatus() { return status; }
        public String getReason() { return reason; }
    }
}
