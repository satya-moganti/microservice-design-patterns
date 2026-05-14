package com.ds.mdp.saga.steps;

import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.saga.SagaContext;
import com.ds.mdp.saga.SagaStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Saga Step 3: Reserve inventory for the order items.
 */
@Component
public class ReserveInventoryStep implements SagaStep<SagaContext> {

    private static final Logger log = LoggerFactory.getLogger(ReserveInventoryStep.class);

    // Simulate inventory availability flag
    private boolean inventoryAvailable = true;

    @Override
    public String getName() {
        return "Reserve Inventory";
    }

    @Override
    public boolean execute(SagaContext context) {
        log.info("Reserving inventory for order: {}", context.getOrder().getOrderId());

        if (!inventoryAvailable) {
            log.error("Inventory reservation failed: Items out of stock");
            context.getOrder().setStatus(OrderStatus.INVENTORY_FAILED);
            return false;
        }

        // Simulate successful inventory reservation
        String reservationId = "INV-" + UUID.randomUUID().toString().substring(0, 8);
        context.setInventoryReservationId(reservationId);
        context.getOrder().setStatus(OrderStatus.INVENTORY_RESERVED);

        log.info("Inventory reserved successfully. ReservationId: {}", reservationId);
        return true;
    }

    @Override
    public void compensate(SagaContext context) {
        log.info("Compensating inventory: Releasing reservation {}",
                context.getInventoryReservationId());
        // In production: call inventory service to release reserved items
        log.info("Inventory released for order: {}", context.getOrder().getOrderId());
    }

    /**
     * For demo purposes: toggle inventory availability.
     */
    public void setInventoryAvailable(boolean available) {
        this.inventoryAvailable = available;
    }
}
