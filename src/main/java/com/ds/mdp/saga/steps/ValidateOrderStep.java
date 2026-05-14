package com.ds.mdp.saga.steps;

import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.saga.SagaContext;
import com.ds.mdp.saga.SagaStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Saga Step 1: Validate the order details.
 */
@Component
public class ValidateOrderStep implements SagaStep<SagaContext> {

    private static final Logger log = LoggerFactory.getLogger(ValidateOrderStep.class);

    @Override
    public String getName() {
        return "Validate Order";
    }

    @Override
    public boolean execute(SagaContext context) {
        log.info("Validating order: {}", context.getOrder().getOrderId());

        // Validate order has items
        if (context.getOrder().getItems() == null || context.getOrder().getItems().isEmpty()) {
            log.error("Order validation failed: No items in order");
            return false;
        }

        // Validate customer ID
        if (context.getOrder().getCustomerId() == null || context.getOrder().getCustomerId().isBlank()) {
            log.error("Order validation failed: No customer ID");
            return false;
        }

        context.getOrder().setStatus(OrderStatus.VALIDATED);
        log.info("Order validated successfully: {}", context.getOrder().getOrderId());
        return true;
    }

    @Override
    public void compensate(SagaContext context) {
        log.info("Compensating order validation: {}", context.getOrder().getOrderId());
        context.getOrder().setStatus(OrderStatus.CANCELLED);
    }
}
