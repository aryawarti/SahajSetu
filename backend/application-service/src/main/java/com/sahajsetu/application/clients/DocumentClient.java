package com.sahajsetu.application.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

/** Asks document-service which document types the citizen has (for the live checklist). */
@Component
public class DocumentClient {

    private static final Logger log = LoggerFactory.getLogger(DocumentClient.class);

    private final RestClient restClient;

    public DocumentClient(@Value("${sahajsetu.clients.document-url}") String documentUrl,
                          @Value("${sahajsetu.internal.token}") String internalToken) {
        this.restClient = RestClient.builder()
                .baseUrl(documentUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public List<String> getProcessedDocumentTypes(UUID citizenId) {
        try {
            return restClient.get()
                    .uri("/internal/documents/{id}/types", citizenId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (Exception e) {
            // Degrade gracefully: an unreachable vault shows everything as missing
            // instead of erroring the whole Track page.
            log.warn("document-service unavailable, assuming no documents: {}", e.getMessage());
            return List.of();
        }
    }
}
