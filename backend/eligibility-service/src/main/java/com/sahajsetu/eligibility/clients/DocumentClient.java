package com.sahajsetu.eligibility.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

/** Asks document-service which document types the citizen already has in the vault. */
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
            // Graceful degradation: if the vault is down we still produce a checklist,
            // just with everything marked "missing" rather than a 500 for the citizen.
            log.warn("document-service unavailable, assuming no documents: {}", e.getMessage());
            return List.of();
        }
    }
}
