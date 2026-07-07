package com.sahajsetu.eligibility.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Asks the AI orchestrator to phrase a deterministic verdict in plain language,
 * grounded in the service's corpus (RAG) and in the citizen's active language.
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final RestClient restClient;

    public AiClient(@Value("${sahajsetu.clients.ai-url}") String aiUrl,
                    @Value("${sahajsetu.internal.token}") String internalToken) {
        this.restClient = RestClient.builder()
                .baseUrl(aiUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public record ExplainRequest(
            String serviceName,
            String corpusRef,
            String verdict,
            List<String> passedReasons,
            List<String> failedReasons,
            List<String> missingReasons,
            String language
    ) {}

    /**
     * Returns null on any failure — the caller falls back to the deterministic
     * rule reasons. The verdict itself never depends on the AI being up
     * (graceful degradation, spec §12).
     */
    public String explainVerdict(ExplainRequest request) {
        try {
            Map<String, String> response = restClient.post()
                    .uri("/ai/explain")
                    .body(request)
                    .retrieve()
                    .body(Map.class);
            return response == null ? null : response.get("explanation");
        } catch (Exception e) {
            log.warn("AI orchestrator unavailable, falling back to rule reasons: {}", e.getMessage());
            return null;
        }
    }
}
