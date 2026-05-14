package com.ds.mdp.cqrs.event;

import com.ds.mdp.cqrs.query.OrderReadModel;
import com.ds.mdp.cqrs.query.QueryHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple in-memory event bus for CQRS event propagation.
 * In production, this would be replaced by Kafka, RabbitMQ, or AWS SNS/SQS.
 */
@Component
public class EventBus {

    private static final Logger log = LoggerFactory.getLogger(EventBus.class);

    private final QueryHandler queryHandler;
    private final List<Event> eventLog = new ArrayList<>();

    public EventBus(QueryHandler queryHandler) {
        this.queryHandler = queryHandler;
    }

    /**
     * Publishes an event and updates the read model.
     */
    public void publish(Event event) {
        log.info("EventBus: Publishing event: {} ({})", event.getEventType(), event.getEventId());
        eventLog.add(event);

        // Handle event and update read model
        if (event instanceof OrderCreatedEvent orderEvent) {
            handleOrderCreated(orderEvent);
        } else if (event instanceof OrderStatusUpdatedEvent statusEvent) {
            handleOrderStatusUpdated(statusEvent);
        }
    }

    private void handleOrderCreated(OrderCreatedEvent event) {
        OrderReadModel readModel = new OrderReadModel();
        readModel.setOrderId(event.getOrder().getOrderId());
        readModel.setCustomerId(event.getOrder().getCustomerId());
        readModel.setItemCount(event.getOrder().getItems() != null ? event.getOrder().getItems().size() : 0);
        readModel.setTotalAmount(event.getOrder().getTotalAmount());
        readModel.setStatus(event.getOrder().getStatus());
        readModel.setCreatedAt(event.getOrder().getCreatedAt());

        queryHandler.updateReadModel(readModel);
    }

    private void handleOrderStatusUpdated(OrderStatusUpdatedEvent event) {
        OrderReadModel readModel = queryHandler.getOrderById(event.getOrderId());
        if (readModel != null) {
            readModel.setStatus(event.getNewStatus());
            queryHandler.updateReadModel(readModel);
        }
    }

    /**
     * Returns all events (for Event Sourcing pattern demonstration).
     */
    public List<Event> getEventLog() {
        return List.copyOf(eventLog);
    }
}
