package com.sahajsetu.document.events;

import com.sahajsetu.document.intelligence.FieldExtractor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published on topic `document.processed` when OCR + extraction finishes.
 *
 * The producer doesn't know (or care) who listens — today it's identity-service
 * (profile merge), application-service (re-check blocked checklists) and
 * notification-service (tell the citizen). New consumers can appear without this
 * service changing at all: that decoupling is the point of the event backbone.
 *
 * eventId lets every consumer deduplicate — Kafka guarantees at-least-once
 * delivery, so the same event may arrive twice; processing it twice must be a no-op.
 */
public record DocumentProcessedEvent(
        UUID eventId,
        UUID citizenId,
        UUID documentId,
        String documentType,
        String source,               // UPLOAD (OCR lane) or DIGILOCKER (verified lane)
        List<FieldExtractor.ExtractedField> extractedFields,
        Instant occurredAt
) {
    public static final String TOPIC = "document.processed";

    public static DocumentProcessedEvent of(UUID citizenId, UUID documentId, String documentType,
                                            String source, List<FieldExtractor.ExtractedField> fields) {
        return new DocumentProcessedEvent(UUID.randomUUID(), citizenId, documentId,
                documentType, source, fields, Instant.now());
    }
}
