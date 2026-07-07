package com.sahajsetu.document.vault;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Metadata for one document in the vault. The file itself lives in object storage. */
@Entity
@Table(name = "documents")
public class Document {

    public enum Status { PROCESSING, PROCESSED, FAILED }

    public enum Source { UPLOAD, DIGILOCKER }   // DIGILOCKER lane arrives in Phase 2

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private UUID citizenId;

    /** Declared by the citizen at upload: aadhaar, income_proof, marksheet, ... */
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String originalFilename;

    /** Object key in MinIO — the DB stores a reference, never file bytes. */
    @Column(nullable = false)
    private String storageRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** JSON of the fields extracted by OCR, kept for auditability. */
    @Column(columnDefinition = "text")
    private String extractedFieldsJson;

    /** Overall extraction confidence, 0.0–1.0. */
    private double confidence;

    private String failureReason;

    @Column(nullable = false)
    private Instant uploadedAt = Instant.now();

    protected Document() {
    }

    public Document(UUID citizenId, String type, String originalFilename,
                    String storageRef, Source source) {
        this.citizenId = citizenId;
        this.type = type;
        this.originalFilename = originalFilename;
        this.storageRef = storageRef;
        this.source = source;
        this.status = Status.PROCESSING;
    }

    public void markProcessed(String extractedFieldsJson, double confidence) {
        this.status = Status.PROCESSED;
        this.extractedFieldsJson = extractedFieldsJson;
        this.confidence = confidence;
    }

    public void markFailed(String reason) {
        this.status = Status.FAILED;
        this.failureReason = reason;
    }

    public UUID getId() { return id; }
    public UUID getCitizenId() { return citizenId; }
    public String getType() { return type; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStorageRef() { return storageRef; }
    public Source getSource() { return source; }
    public Status getStatus() { return status; }
    public String getExtractedFieldsJson() { return extractedFieldsJson; }
    public double getConfidence() { return confidence; }
    public String getFailureReason() { return failureReason; }
    public Instant getUploadedAt() { return uploadedAt; }
}
