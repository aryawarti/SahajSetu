package com.sahajsetu.identity.events;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Idempotency ledger: one row per event this service has already handled.
 *
 * Kafka delivers at-least-once, so the same event can arrive twice (rebalance,
 * retry, redeploy). Before processing we INSERT the eventId — the primary key
 * makes the second insert fail, and we skip. Simple, transactional, explainable.
 */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    private UUID eventId;

    @Column(nullable = false)
    private Instant processedAt = Instant.now();

    protected ProcessedEvent() {
    }

    public ProcessedEvent(UUID eventId) {
        this.eventId = eventId;
    }

    public UUID getEventId() { return eventId; }
    public Instant getProcessedAt() { return processedAt; }
}
