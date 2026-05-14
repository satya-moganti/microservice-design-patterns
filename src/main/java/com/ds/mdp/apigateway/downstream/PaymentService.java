package com.ds.mdp.apigateway.downstream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Downstream Payment Service.
 * In production, this would be a separate microservice handling payment processing.
 * The API Gateway routes payment-related requests to this service.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final Map<String, PaymentRecord> paymentStore = new ConcurrentHashMap<>();

    /**
     * Processes a payment for an order.
     */
    public PaymentRecord processPayment(String orderId, String customerId, BigDecimal amount) {
        log.info("[PaymentService] Processing payment for order: {}, amount: {}", orderId, amount);

        // Simulate payment validation
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Invalid payment amount");
        }

        if (amount.compareTo(new BigDecimal("50000")) > 0) {
            log.warn("[PaymentService] Payment declined: amount {} exceeds limit", amount);
            return new PaymentRecord(orderId, customerId, amount, "DECLINED", "Amount exceeds limit");
        }

        // Simulate successful payment
        String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 8);
        PaymentRecord record = new PaymentRecord(paymentId, orderId, customerId, amount, "COMPLETED");
        paymentStore.put(paymentId, record);

        log.info("[PaymentService] Payment processed successfully: {}", paymentId);
        return record;
    }

    /**
     * Refunds a payment.
     */
    public PaymentRecord refundPayment(String paymentId) {
        log.info("[PaymentService] Refunding payment: {}", paymentId);

        PaymentRecord original = paymentStore.get(paymentId);
        if (original == null) {
            throw new IllegalArgumentException("Payment not found: " + paymentId);
        }

        String refundId = "REF-" + UUID.randomUUID().toString().substring(0, 8);
        PaymentRecord refund = new PaymentRecord(refundId, original.getOrderId(),
                original.getCustomerId(), original.getAmount(), "REFUNDED");
        paymentStore.put(refundId, refund);

        log.info("[PaymentService] Refund processed: {}", refundId);
        return refund;
    }

    /**
     * Gets payment status.
     */
    public PaymentRecord getPayment(String paymentId) {
        return paymentStore.get(paymentId);
    }

    /**
     * Payment record model.
     */
    public static class PaymentRecord {
        private final String paymentId;
        private final String orderId;
        private final String customerId;
        private final BigDecimal amount;
        private final String status;
        private final String reason;
        private final LocalDateTime processedAt;

        public PaymentRecord(String orderId, String customerId, BigDecimal amount,
                             String status, String reason) {
            this.paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 8);
            this.orderId = orderId;
            this.customerId = customerId;
            this.amount = amount;
            this.status = status;
            this.reason = reason;
            this.processedAt = LocalDateTime.now();
        }

        public PaymentRecord(String paymentId, String orderId, String customerId,
                             BigDecimal amount, String status) {
            this.paymentId = paymentId;
            this.orderId = orderId;
            this.customerId = customerId;
            this.amount = amount;
            this.status = status;
            this.reason = null;
            this.processedAt = LocalDateTime.now();
        }

        public String getPaymentId() { return paymentId; }
        public String getOrderId() { return orderId; }
        public String getCustomerId() { return customerId; }
        public BigDecimal getAmount() { return amount; }
        public String getStatus() { return status; }
        public String getReason() { return reason; }
        public LocalDateTime getProcessedAt() { return processedAt; }
    }
}
