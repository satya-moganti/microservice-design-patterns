package com.ds.mdp.saga.steps;

import com.ds.mdp.common.model.OrderStatus;
import com.ds.mdp.saga.SagaContext;
import com.ds.mdp.saga.SagaStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Saga Step 2: Process payment for the order.
 */
@Component
public class ProcessPaymentStep implements SagaStep<SagaContext> {

    private static final Logger log = LoggerFactory.getLogger(ProcessPaymentStep.class);

    @Override
    public String getName() {
        return "Process Payment";
    }

    @Override
    public boolean execute(SagaContext context) {
        log.info("Processing payment for order: {}", context.getOrder().getOrderId());

        BigDecimal amount = context.getOrder().getTotalAmount();

        // Simulate payment processing (fail for amounts > 10000)
        if (amount != null && amount.compareTo(new BigDecimal("10000")) > 0) {
            log.error("Payment failed: Amount {} exceeds limit", amount);
            context.getOrder().setStatus(OrderStatus.PAYMENT_FAILED);
            return false;
        }

        // Simulate successful payment
        String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 8);
        context.setPaymentId(paymentId);
        context.getOrder().setStatus(OrderStatus.PAYMENT_COMPLETED);

        log.info("Payment processed successfully. PaymentId: {}", paymentId);
        return true;
    }

    @Override
    public void compensate(SagaContext context) {
        log.info("Compensating payment: Refunding payment {}", context.getPaymentId());
        // In production: call payment service to refund
        context.getOrder().setStatus(OrderStatus.COMPENSATED);
        log.info("Payment refunded successfully for order: {}", context.getOrder().getOrderId());
    }
}
