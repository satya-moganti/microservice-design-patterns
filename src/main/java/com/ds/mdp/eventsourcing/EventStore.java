package com.ds.mdp.eventsourcing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * PATTERN: Event Sourcing
 *
 * Event Sourcing stores the state of an entity as a sequence of state-changing events.
 * Instead of storing the current state, we store all events that led to the current state.
 *
 * Key Concepts:
 * - Events are immutable facts that happened in the past
 * - Current state is derived by replaying events
 * - Complete audit trail is maintained
 * - Temporal queries are possible (state at any point in time)
 *
 * Advantages:
 * - Complete audit log
 * - Ability to reconstruct past states
 * - Event replay for debugging
 * - Natural fit with CQRS
 *
 * Usage: Store domain events and rebuild aggregate state by replaying them.
 */
@Component
public class EventStore {

    private static final Logger log = LoggerFactory.getLogger(EventStore.class);

    // Event store: aggregateId -> list of events
    private final Map<String, List<DomainEvent>> store = new ConcurrentHashMap<>();

    /**
     * Appends an event to the event store for a given aggregate.
     */
    public void append(String aggregateId, DomainEvent event) {
        store.computeIfAbsent(aggregateId, k -> new ArrayList<>()).add(event);
        log.info("EventStore: Appended event '{}' for aggregate: {} (version: {})",
                event.getEventType(), aggregateId, event.getVersion());
    }

    /**
     * Retrieves all events for a given aggregate.
     */
    public List<DomainEvent> getEvents(String aggregateId) {
        return store.getOrDefault(aggregateId, List.of());
    }

    /**
     * Retrieves events for a given aggregate up to a specific version.
     * Useful for temporal queries (state at a point in time).
     */
    public List<DomainEvent> getEventsUpToVersion(String aggregateId, int version) {
        return getEvents(aggregateId).stream()
                .filter(e -> e.getVersion() <= version)
                .collect(Collectors.toList());
    }

    /**
     * Gets the current version (number of events) for an aggregate.
     */
    public int getCurrentVersion(String aggregateId) {
        return getEvents(aggregateId).size();
    }

    /**
     * Gets all aggregate IDs in the store.
     */
    public List<String> getAllAggregateIds() {
        return List.copyOf(store.keySet());
    }
}
