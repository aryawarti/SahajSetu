package com.sahajsetu.application.tracking;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Audit trail: every status transition, forever. Rendered as the Track-page timeline. */
@Entity
@Table(name = "application_history")
public class ApplicationHistory {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private UUID applicationId;

    private String fromStatus;

    @Column(nullable = false)
    private String toStatus;

    @Column(nullable = false)
    private Instant at = Instant.now();

    protected ApplicationHistory() {
    }

    public ApplicationHistory(UUID applicationId, String fromStatus, String toStatus) {
        this.applicationId = applicationId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
    }

    public UUID getApplicationId() { return applicationId; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public Instant getAt() { return at; }
}
