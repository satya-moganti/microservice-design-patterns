package com.ds.mdp.apigateway.downstream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Downstream Notification Service.
 * In production, this would be a separate microservice handling email, SMS, and push notifications.
 * The API Gateway routes notification-related requests to this service.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final Map<String, List<Notification>> notificationStore = new ConcurrentHashMap<>();

    /**
     * Sends an order confirmation notification.
     */
    public Notification sendOrderConfirmation(String orderId, String customerId) {
        log.info("[NotificationService] Sending order confirmation: order={}, customer={}",
                orderId, customerId);

        Notification notification = new Notification(
                orderId, customerId, "ORDER_CONFIRMATION",
                "Your order " + orderId + " has been confirmed.",
                "EMAIL"
        );

        notificationStore.computeIfAbsent(customerId, k -> new ArrayList<>()).add(notification);
        log.info("[NotificationService] Notification sent: {}", notification.getNotificationId());
        return notification;
    }

    /**
     * Sends a payment confirmation notification.
     */
    public Notification sendPaymentConfirmation(String orderId, String customerId, String paymentId) {
        log.info("[NotificationService] Sending payment confirmation: payment={}", paymentId);

        Notification notification = new Notification(
                orderId, customerId, "PAYMENT_CONFIRMATION",
                "Payment " + paymentId + " for order " + orderId + " has been processed.",
                "EMAIL"
        );

        notificationStore.computeIfAbsent(customerId, k -> new ArrayList<>()).add(notification);
        return notification;
    }

    /**
     * Sends a shipping notification.
     */
    public Notification sendShippingNotification(String orderId, String customerId, String trackingId) {
        log.info("[NotificationService] Sending shipping notification: order={}", orderId);

        Notification notification = new Notification(
                orderId, customerId, "SHIPPING_UPDATE",
                "Your order " + orderId + " has been shipped. Tracking: " + trackingId,
                "SMS"
        );

        notificationStore.computeIfAbsent(customerId, k -> new ArrayList<>()).add(notification);
        return notification;
    }

    /**
     * Gets all notifications for a customer.
     */
    public List<Notification> getNotifications(String customerId) {
        return notificationStore.getOrDefault(customerId, List.of());
    }

    /**
     * Notification model.
     */
    public static class Notification {
        private final String notificationId;
        private final String orderId;
        private final String customerId;
        private final String type;
        private final String message;
        private final String channel;
        private final String status;
        private final LocalDateTime sentAt;

        public Notification(String orderId, String customerId, String type,
                            String message, String channel) {
            this.notificationId = "NOTIF-" + System.currentTimeMillis();
            this.orderId = orderId;
            this.customerId = customerId;
            this.type = type;
            this.message = message;
            this.channel = channel;
            this.status = "SENT";
            this.sentAt = LocalDateTime.now();
        }

        public String getNotificationId() { return notificationId; }
        public String getOrderId() { return orderId; }
        public String getCustomerId() { return customerId; }
        public String getType() { return type; }
        public String getMessage() { return message; }
        public String getChannel() { return channel; }
        public String getStatus() { return status; }
        public LocalDateTime getSentAt() { return sentAt; }
    }
}
