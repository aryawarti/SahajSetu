package com.sahajsetu.application.tracking;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One citizen's application for one government service — the long-lived, stateful
 * entity at the heart of Mode 2.
 *
 * The status flow mirrors reality for an assist-only platform:
 *
 *   PREPARING        → gathering documents (checklist incomplete)
 *   READY_TO_SUBMIT  → everything prepared; citizen takes it to the official channel
 *   SUBMITTED        → citizen told us they submitted (we never submit for them)
 *   UNDER_REVIEW     → department is processing (citizen updates from official portal)
 *   COMPLETED        → issued/approved
 *   REJECTED         → rejected (grievance/appeal module is the Phase 3 fast-follow)
 *
 * PREPARING → READY_TO_SUBMIT happens AUTOMATICALLY when a `document.processed`
 * event completes the checklist. The later transitions are citizen-reported.
 */
@Entity
@Table(name = "applications",
       uniqueConstraints = @UniqueConstraint(columnNames = {"citizenId", "serviceId"}))
public class Application {

    public enum Status { PREPARING, READY_TO_SUBMIT, SUBMITTED, UNDER_REVIEW, COMPLETED, REJECTED }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private UUID citizenId;

    @Column(nullable = false)
    private String serviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PREPARING;

    /** JSON of the citizen-reviewed form values (saved from the Apply page). */
    @Column(columnDefinition = "text")
    private String formDataJson;

    /** Copied from the service config at creation; drives reminders. */
    private LocalDate deadline;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Application() {
    }

    public Application(UUID citizenId, String serviceId, LocalDate deadline) {
        this.citizenId = citizenId;
        this.serviceId = serviceId;
        this.deadline = deadline;
    }

    public void moveTo(Status newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }

    public void saveForm(String formDataJson) {
        this.formDataJson = formDataJson;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCitizenId() { return citizenId; }
    public String getServiceId() { return serviceId; }
    public Status getStatus() { return status; }
    public String getFormDataJson() { return formDataJson; }
    public LocalDate getDeadline() { return deadline; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
