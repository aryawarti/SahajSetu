package com.sahajsetu.application.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.application.tracking.ApplicationTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * When any document finishes processing, re-check this citizen's PREPARING
 * applications — completing a checklist auto-promotes to READY_TO_SUBMIT.
 *
 * No dedup ledger needed here: the re-check is naturally idempotent
 * (recomputing a checklist twice gives the same answer; the promotion guard
 * checks current status first).
 */
@Component
public class DocumentProcessedListener {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessedListener.class);

    private final ApplicationTrackingService tracking;
    private final ObjectMapper objectMapper;

    public DocumentProcessedListener(ApplicationTrackingService tracking, ObjectMapper objectMapper) {
        this.tracking = tracking;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "document.processed", groupId = "application-service")
    public void onDocumentProcessed(String message) throws Exception {
        JsonNode event = objectMapper.readTree(message);
        UUID citizenId = UUID.fromString(event.get("citizenId").asText());
        log.info("document.processed for citizen {} — re-checking open applications", citizenId);
        tracking.onDocumentProcessed(citizenId);
    }
}
