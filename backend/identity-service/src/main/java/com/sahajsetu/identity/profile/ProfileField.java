package com.sahajsetu.identity.profile;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One fact we know about a citizen, e.g. key="annualIncome", value="180000".
 *
 * Why one row per field instead of one wide profile table?
 * Because every fact needs its own provenance: where it came from (source), how sure we
 * are (confidence), and whether the citizen confirmed it (verified). A wrong OCR'd income
 * must never silently deny someone a scheme — low-confidence fields are surfaced to the
 * citizen for confirmation before eligibility trusts them (spec §5.6).
 */
@Entity
@Table(name = "profile_fields",
       uniqueConstraints = @UniqueConstraint(columnNames = {"citizenId", "fieldKey"}))
public class ProfileField {

    /** Where a value came from. Order matters: it doubles as trust precedence. */
    public enum Source {
        MANUAL,      // typed by the citizen
        DOCUMENT,    // extracted by OCR from an uploaded document
        DIGILOCKER   // fetched verified from DigiLocker (Phase 2) — highest trust
    }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private UUID citizenId;

    @Column(nullable = false)
    private String fieldKey;

    @Column(nullable = false)
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    /** 0.0–1.0. Manual entries are 1.0 (the citizen said so); OCR carries its real score. */
    @Column(nullable = false)
    private double confidence;

    /** True once the citizen has confirmed the value (or it came from a verified source). */
    @Column(nullable = false)
    private boolean verified;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected ProfileField() {
    }

    public ProfileField(UUID citizenId, String fieldKey, String value,
                        Source source, double confidence, boolean verified) {
        this.citizenId = citizenId;
        this.fieldKey = fieldKey;
        this.value = value;
        this.source = source;
        this.confidence = confidence;
        this.verified = verified;
    }

    public void updateValue(String value, Source source, double confidence, boolean verified) {
        this.value = value;
        this.source = source;
        this.confidence = confidence;
        this.verified = verified;
        this.updatedAt = Instant.now();
    }

    public void confirm(String confirmedValue) {
        this.value = confirmedValue;
        this.confidence = 1.0;
        this.verified = true;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCitizenId() { return citizenId; }
    public String getFieldKey() { return fieldKey; }
    public String getValue() { return value; }
    public Source getSource() { return source; }
    public double getConfidence() { return confidence; }
    public boolean isVerified() { return verified; }
    public Instant getUpdatedAt() { return updatedAt; }
}
