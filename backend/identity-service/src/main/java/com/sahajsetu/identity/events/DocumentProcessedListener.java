package com.sahajsetu.identity.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.identity.profile.ProfileField;
import com.sahajsetu.identity.profile.ProfileService;
import com.sahajsetu.identity.profile.dto.ExtractedFieldDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Kafka consumer for `document.processed` (spec §10.2 step 4):
 * a document finished OCR somewhere → merge its extracted fields into the profile.
 *
 * Idempotent: the eventId is recorded in processed_events inside the SAME transaction
 * as the profile merge, so a redelivered event is detected and skipped — reprocessing
 * never double-applies fields.
 */
@Component
public class DocumentProcessedListener {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessedListener.class);

    private final ProfileService profileService;
    private final ProcessedEventRepository processedEvents;
    private final ObjectMapper objectMapper;

    public DocumentProcessedListener(ProfileService profileService,
                                     ProcessedEventRepository processedEvents,
                                     ObjectMapper objectMapper) {
        this.profileService = profileService;
        this.processedEvents = processedEvents;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "document.processed", groupId = "identity-service")
    @Transactional
    public void onDocumentProcessed(String message) throws Exception {
        JsonNode event = objectMapper.readTree(message);
        UUID eventId = UUID.fromString(event.get("eventId").asText());

        if (processedEvents.existsByEventId(eventId)) {
            log.info("Skipping already-processed event {}", eventId);
            return;
        }

        UUID citizenId = UUID.fromString(event.get("citizenId").asText());

        // The verified lane (DigiLocker) carries full trust; the OCR lane carries
        // its confidence scores and goes through confirm-before-trust.
        ProfileField.Source source = "DIGILOCKER".equals(event.path("source").asText())
                ? ProfileField.Source.DIGILOCKER
                : ProfileField.Source.DOCUMENT;

        List<ExtractedFieldDto> fields = new ArrayList<>();
        for (JsonNode field : event.get("extractedFields")) {
            fields.add(new ExtractedFieldDto(
                    field.get("key").asText(),
                    field.get("value").asText(),
                    field.get("confidence").asDouble(),
                    source));
        }

        profileService.mergeExtractedFields(citizenId, fields);
        processedEvents.save(new ProcessedEvent(eventId));
        log.info("Merged {} extracted field(s) into profile of citizen {} (event {})",
                fields.size(), citizenId, eventId);
    }
}
