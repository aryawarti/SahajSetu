package com.sahajsetu.eligibility.clients;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/**
 * Reads the citizen's trusted profile values from identity-service.
 * Service-to-service REST, authenticated with the shared internal token.
 * // PHASE-2: resolved by service discovery (Eureka) instead of a configured URL.
 */
@Component
public class ProfileClient {

    private final RestClient restClient;

    public ProfileClient(@Value("${sahajsetu.clients.identity-url}") String identityUrl,
                         @Value("${sahajsetu.internal.token}") String internalToken) {
        this.restClient = RestClient.builder()
                .baseUrl(identityUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public Map<String, String> getTrustedProfile(UUID citizenId) {
        return restClient.get()
                .uri("/internal/profiles/{id}", citizenId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
