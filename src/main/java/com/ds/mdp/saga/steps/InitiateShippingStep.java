package com.ds.mdp.saga.steps;

import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.saga.SagaContext;
import com.ds.mdp.saga.SagaStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Saga Step 4: Initiate shipping for the order.
 */
@Component
public class InitiateShippingStep implements SagaStep<SagaContext> {

    private static final Logger log = LoggerFactory.getLogger(InitiateShippingStep.class);

    @Override
    public String getName() {
        return "Initiate Shipping";
    }

    @Override
    public boolean execute(SagaContext context) {
        log.info("Initiating shipping for order: {}", context.getOrder().getOrderId());

        // Simulate shipping initiation
        String shippingId = "SHIP-" + UUID.randomUUID().toString().substring(0, 8);
        context.setShippingId(shippingId);
        context.getOrder().setStatus(OrderStatus.SHIPPING_INITIATED);

        log.info("Shipping initiated successfully. ShippingId: {}", shippingId);
        return true;
    }

    @Override
    public void compensate(SagaContext context) {
        log.info("Compensating shipping: Cancelling shipment {}", context.getShippingId());
        // In production: call shipping service to cancel shipment
        log.info("Shipping cancelled for order: {}", context.getOrder().getOrderId());
    }
}
