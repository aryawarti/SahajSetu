package com.sahajsetu.notification.feed;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** One entry in a citizen's notification feed. */
@Entity
@Table(name = "notifications")
public class Notification {

    public enum Type { DOCUMENT_PROCESSED, STATUS_CHANGED, DEADLINE_REMINDER }

    @Id
    @GeneratedValue
    private UUID id;

    /**
     * The originating event's id — unique-constrained, so a redelivered Kafka event
     * cannot create a duplicate notification (idempotent consumer).
     */
    @Column(nullable = false, unique = true)
    private UUID eventId;

    @Column(nullable = false)
    private UUID citizenId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Column(nullable = false, length = 500)
    private String messageEn;

    @Column(nullable = false, length = 500)
    private String messageHi;

    @Column(nullable = false)
    private boolean read = false;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Notification() {
    }

    public Notification(UUID eventId, UUID citizenId, Type type, String messageEn, String messageHi) {
        this.eventId = eventId;
        this.citizenId = citizenId;
        this.type = type;
        this.messageEn = messageEn;
        this.messageHi = messageHi;
    }

    public void markRead() {
        this.read = true;
    }

    public UUID getId() { return id; }
    public UUID getEventId() { return eventId; }
    public UUID getCitizenId() { return citizenId; }
    public Type getType() { return type; }
    public String getMessageEn() { return messageEn; }
    public String getMessageHi() { return messageHi; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }
}
