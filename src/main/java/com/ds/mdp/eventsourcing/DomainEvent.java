package com.ds.mdp.eventsourcing;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Represents an immutable domain event in the Event Sourcing pattern.
 */
public class DomainEvent {

    private final String eventId;
    private final String aggregateId;
    private final String eventType;
    private final int version;
    private final Map<String, Object> data;
    private final LocalDateTime occurredAt;

    public DomainEvent(String aggregateId, String eventType, int version, Map<String, Object> data) {
        this.eventId = UUID.randomUUID().toString();
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.version = version;
        this.data = Map.copyOf(data); // Immutable copy
        this.occurredAt = LocalDateTime.now();
    }

    public String getEventId() { return eventId; }
    public String getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public int getVersion() { return version; }
    public Map<String, Object> getData() { return data; }
    public LocalDateTime getOccurredAt() { return occurredAt; }

    @Override
    public String toString() {
        return "DomainEvent{eventType='" + eventType + "', aggregateId='" + aggregateId +
                "', version=" + version + ", occurredAt=" + occurredAt + "}";
    }
}
