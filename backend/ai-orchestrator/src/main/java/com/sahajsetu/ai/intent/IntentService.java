package com.sahajsetu.ai.intent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Intent → Process translation, the signature GenAI feature (spec §7.2):
 * "I lost my PAN" / "मुझे छात्रवृत्ति चाहिए" → the right government service,
 * or an honest QUESTION / OUT_OF_SCOPE.
 *
 * The classifier's vocabulary is the live service catalog fetched from
 * eligibility-service — add a service config and the classifier knows it, no code
 * change. Spring AI's `.entity()` (structured output) parses the LLM's reply
 * straight into the IntentResult record, so downstream code never string-munges.
 *
 * Note the division of labor, same as everywhere: the LLM CLASSIFIES (a language
 * task); it never decides eligibility.
 */
@Service
public class IntentService {

    private static final Logger log = LoggerFactory.getLogger(IntentService.class);

    /**
     * type:
     *   SERVICE      → serviceId names a catalog service; frontend routes to Apply
     *   QUESTION     → informational; frontend forwards the text to /ai/ask (RAG, gated)
     *   OUT_OF_SCOPE → not a government-service matter (loans, private products…);
     *                  declined politely, consistent with spec §6.3
     */
    public record IntentResult(String type, String serviceId, String reply) {}

    public record CatalogEntry(String serviceId, String name, String description) {}

    private final ChatClient chatClient;
    private final RestClient eligibilityClient;

    // The catalog changes only when configs change — cache it briefly.
    private volatile List<CatalogEntry> catalogCache = List.of();
    private volatile Instant catalogFetchedAt = Instant.EPOCH;

    public IntentService(ChatClient.Builder chatClientBuilder,
                         @Value("${sahajsetu.clients.eligibility-url}") String eligibilityUrl,
                         @Value("${sahajsetu.internal.token}") String internalToken) {
        this.chatClient = chatClientBuilder.build();
        this.eligibilityClient = RestClient.builder()
                .baseUrl(eligibilityUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public IntentResult classify(String text, String language) {
        List<CatalogEntry> catalog = catalog();

        String services = catalog.stream()
                .map(s -> "- %s: %s — %s".formatted(s.serviceId(), s.name(), s.description()))
                .collect(Collectors.joining("\n"));

        IntentResult result = chatClient.prompt()
                .user("""
                        You are the intent classifier for SahajSetu, an assistant for Indian \
                        government services. A citizen wrote (possibly in Hindi or Hinglish):

                        "%s"

                        Known government services:
                        %s

                        Classify the citizen's intent:
                        - If they want to APPLY for / obtain one of the known services, \
                          type=SERVICE and serviceId=<that id>.
                        - If they are asking an informational QUESTION about government \
                          services or rules, type=QUESTION and serviceId=null.
                        - If the request is not about government services at all (private \
                          loans, insurance shopping, tech support…), type=OUT_OF_SCOPE and \
                          serviceId=null.

                        Also write `reply`: ONE short sentence in %s confirming what you \
                        understood (e.g. "You want to apply for an Income Certificate — \
                        let's start."). For OUT_OF_SCOPE, politely say this is outside what \
                        SahajSetu covers and name the kind of help they should seek instead.
                        """.formatted(text, services, "hi".equals(language) ? "Hindi" : "English"))
                .call()
                .entity(IntentResult.class);   // Spring AI structured output → typed record

        // Never trust an LLM-emitted id blindly: validate against the real catalog.
        if (result != null && "SERVICE".equalsIgnoreCase(result.type())
                && catalog.stream().noneMatch(s -> s.serviceId().equals(result.serviceId()))) {
            log.warn("LLM suggested unknown serviceId '{}' — downgrading to QUESTION", result.serviceId());
            return new IntentResult("QUESTION", null, result.reply());
        }
        return result;
    }

    private List<CatalogEntry> catalog() {
        if (Duration.between(catalogFetchedAt, Instant.now()).toMinutes() >= 5 || catalogCache.isEmpty()) {
            try {
                List<CatalogEntry> fetched = eligibilityClient.get()
                        .uri("/internal/services")
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});
                if (fetched != null && !fetched.isEmpty()) {
                    catalogCache = fetched;
                    catalogFetchedAt = Instant.now();
                }
            } catch (Exception e) {
                log.warn("Could not refresh service catalog: {}", e.getMessage());
            }
        }
        return catalogCache;
    }
}
