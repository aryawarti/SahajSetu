package com.sahajsetu.document.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Thin wrapper: serialize the event to JSON and send it, keyed by citizenId.
 *
 * Keying by citizen keeps all of one citizen's events in the same partition,
 * which preserves their ordering — document A's event never overtakes document B's
 * for the same person.
 */
@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public EventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(DocumentProcessedEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(DocumentProcessedEvent.TOPIC, event.citizenId().toString(), json);
            log.info("Published {} for document {}", DocumentProcessedEvent.TOPIC, event.documentId());
        } catch (Exception e) {
            // The document is already saved as PROCESSED — losing the event only delays
            // downstream updates until the next upload. Kafka's own retries cover
            // transient broker issues; a permanent failure lands here in the log.
            log.error("Failed to publish {}: {}", DocumentProcessedEvent.TOPIC, e.getMessage());
        }
    }
}
