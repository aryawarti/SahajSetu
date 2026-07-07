package com.sahajsetu.application.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * Emits this service's two domain events. Notification-service consumes both;
 * anything else (analytics, an SMS gateway, a CSC-operator dashboard) can join
 * later without this code changing.
 */
@Component
public class EventPublisher {

    public static final String STATUS_CHANGED = "application.status.changed";
    public static final String DEADLINE_APPROACHING = "application.deadline.approaching";

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public EventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void statusChanged(UUID citizenId, UUID applicationId, String serviceId,
                              String serviceName, String fromStatus, String toStatus) {
        send(STATUS_CHANGED, citizenId, Map.of(
                "eventId", UUID.randomUUID().toString(),
                "citizenId", citizenId.toString(),
                "applicationId", applicationId.toString(),
                "serviceId", serviceId,
                "serviceName", serviceName,
                "fromStatus", fromStatus == null ? "" : fromStatus,
                "toStatus", toStatus,
                "occurredAt", Instant.now().toString()));
    }

    public void deadlineApproaching(UUID citizenId, UUID applicationId, String serviceId,
                                    String serviceName, LocalDate deadline, long daysLeft) {
        send(DEADLINE_APPROACHING, citizenId, Map.of(
                // Deterministic id per application+day: the daily sweep can run twice
                // without producing duplicate reminders (idempotency by construction).
                "eventId", UUID.nameUUIDFromBytes(
                        (applicationId + ":" + LocalDate.now()).getBytes()).toString(),
                "citizenId", citizenId.toString(),
                "applicationId", applicationId.toString(),
                "serviceId", serviceId,
                "serviceName", serviceName,
                "deadline", deadline.toString(),
                "daysLeft", String.valueOf(daysLeft)));
    }

    private void send(String topic, UUID citizenId, Map<String, String> payload) {
        try {
            kafkaTemplate.send(topic, citizenId.toString(), objectMapper.writeValueAsString(payload));
            log.info("Published {} for citizen {}", topic, citizenId);
        } catch (Exception e) {
            log.error("Failed to publish {}: {}", topic, e.getMessage());
        }
    }
}
