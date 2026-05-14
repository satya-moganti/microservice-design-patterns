package com.ds.mdp.cqrs.event;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Base class for all domain events.
 */
public abstract class Event {

    private final String eventId;
    private final String eventType;
    private final LocalDateTime occurredAt;

    protected Event(String eventType) {
        this.eventId = UUID.randomUUID().toString();
        this.eventType = eventType;
        this.occurredAt = LocalDateTime.now();
    }

    public String getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
}
