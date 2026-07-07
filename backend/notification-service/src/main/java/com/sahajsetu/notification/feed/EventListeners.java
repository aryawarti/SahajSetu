package com.sahajsetu.notification.feed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The service's entire "business logic": event in → readable notification out.
 * Both language variants are stored so the feed renders instantly in en/hi
 * (content strategy 2 of the i18n design — store multilingually, spec §11.5).
 *
 * Idempotency: eventId is unique in the table; a redelivered event is skipped.
 */
@Component
public class EventListeners {

    private static final Logger log = LoggerFactory.getLogger(EventListeners.class);

    private final NotificationRepository repository;
    private final ObjectMapper objectMapper;

    public EventListeners(NotificationRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "document.processed", groupId = "notification-service")
    public void onDocumentProcessed(String message) throws Exception {
        JsonNode event = objectMapper.readTree(message);
        String type = event.get("documentType").asText();
        int fieldCount = event.get("extractedFields").size();

        save(event, Notification.Type.DOCUMENT_PROCESSED,
                "Your document '%s' was processed — %d detail(s) added to your profile."
                        .formatted(type, fieldCount),
                "आपका दस्तावेज़ '%s' प्रोसेस हो गया — आपकी प्रोफ़ाइल में %d विवरण जुड़े।"
                        .formatted(type, fieldCount));
    }

    @KafkaListener(topics = "application.status.changed", groupId = "notification-service")
    public void onStatusChanged(String message) throws Exception {
        JsonNode event = objectMapper.readTree(message);
        String serviceName = event.get("serviceName").asText();
        String toStatus = event.get("toStatus").asText();

        save(event, Notification.Type.STATUS_CHANGED,
                "%s: status is now %s.".formatted(serviceName, pretty(toStatus)),
                "%s: स्थिति अब %s है।".formatted(serviceName, prettyHi(toStatus)));
    }

    @KafkaListener(topics = "application.deadline.approaching", groupId = "notification-service")
    public void onDeadlineApproaching(String message) throws Exception {
        JsonNode event = objectMapper.readTree(message);
        String serviceName = event.get("serviceName").asText();
        String daysLeft = event.get("daysLeft").asText();
        String deadline = event.get("deadline").asText();

        save(event, Notification.Type.DEADLINE_REMINDER,
                "%s deadline in %s day(s) (%s) — don't miss it!".formatted(serviceName, daysLeft, deadline),
                "%s की अंतिम तिथि %s दिन में (%s) — चूकें नहीं!".formatted(serviceName, daysLeft, deadline));
    }

    private void save(JsonNode event, Notification.Type type, String en, String hi) {
        UUID eventId = UUID.fromString(event.get("eventId").asText());
        if (repository.existsByEventId(eventId)) {
            log.info("Skipping duplicate event {}", eventId);
            return;
        }
        UUID citizenId = UUID.fromString(event.get("citizenId").asText());
        repository.save(new Notification(eventId, citizenId, type, en, hi));
        log.info("Notification stored for citizen {}: {}", citizenId, en);
    }

    private String pretty(String status) {
        return status.replace('_', ' ').toLowerCase();
    }

    private String prettyHi(String status) {
        return switch (status) {
            case "PREPARING" -> "तैयारी में";
            case "READY_TO_SUBMIT" -> "जमा करने के लिए तैयार";
            case "SUBMITTED" -> "जमा किया गया";
            case "UNDER_REVIEW" -> "समीक्षा में";
            case "COMPLETED" -> "पूर्ण";
            case "REJECTED" -> "अस्वीकृत";
            default -> status;
        };
    }
}
