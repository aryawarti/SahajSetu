package com.sahajsetu.eligibility.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.eligibility.clients.AiClient;
import com.sahajsetu.eligibility.clients.ProfileClient;
import com.sahajsetu.eligibility.config.ServiceConfig;
import com.sahajsetu.eligibility.config.ServiceConfigStore;
import com.sahajsetu.eligibility.engine.RuleEvaluator.RuleResult;
import com.sahajsetu.eligibility.engine.RuleEvaluator.RuleStatus;
import com.sahajsetu.eligibility.engine.RuleEvaluator.Verdict;
import com.sahajsetu.eligibility.engine.dto.VerdictResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Orchestrates one eligibility check (spec §10.1):
 * profile (identity-service) → deterministic rules → AI-phrased explanation.
 *
 * The DECISION is made by RuleEvaluator only. The AI phrases the "why" and is
 * allowed to fail — we then fall back to the deterministic per-rule reasons.
 */
@Service
public class EligibilityService {

    private static final Logger log = LoggerFactory.getLogger(EligibilityService.class);

    private final ServiceConfigStore configStore;
    private final RuleEvaluator ruleEvaluator;
    private final ProfileClient profileClient;
    private final AiClient aiClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Duration verdictTtl;

    public EligibilityService(ServiceConfigStore configStore,
                              RuleEvaluator ruleEvaluator,
                              ProfileClient profileClient,
                              AiClient aiClient,
                              StringRedisTemplate redis,
                              ObjectMapper objectMapper,
                              @Value("${sahajsetu.cache.verdict-ttl-seconds}") long verdictTtlSeconds) {
        this.configStore = configStore;
        this.ruleEvaluator = ruleEvaluator;
        this.profileClient = profileClient;
        this.aiClient = aiClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.verdictTtl = Duration.ofSeconds(verdictTtlSeconds);
    }

    /** Discovery: evaluate the citizen against every configured service, best matches first. */
    public List<VerdictResponse> matchAll(UUID citizenId, String lang) {
        Map<String, String> profile = profileClient.getTrustedProfile(citizenId);

        return configStore.getAll().stream()
                .map(config -> buildVerdict(config, profile, lang, false))
                .sorted(Comparator.comparingInt(v -> rank(v.verdict())))
                .toList();
    }

    /** Single service, with the AI-phrased explanation (cached briefly in Redis). */
    public VerdictResponse checkOne(UUID citizenId, String serviceId, String lang) {
        String cacheKey = "verdict:%s:%s:%s".formatted(citizenId, serviceId, lang);

        VerdictResponse cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }

        ServiceConfig config = configStore.get(serviceId);
        Map<String, String> profile = profileClient.getTrustedProfile(citizenId);
        VerdictResponse response = buildVerdict(config, profile, lang, true);

        writeCache(cacheKey, response);
        return response;
    }

    private VerdictResponse buildVerdict(ServiceConfig config, Map<String, String> profile,
                                         String lang, boolean withAiExplanation) {
        Verdict verdict = ruleEvaluator.evaluate(config.eligibilityRules(), profile);

        List<VerdictResponse.RuleResultDto> ruleDtos = verdict.ruleResults().stream()
                .map(r -> toDto(r, lang))
                .toList();

        String explanation = withAiExplanation
                ? explain(config, verdict, lang)
                : null;

        return new VerdictResponse(
                config.serviceId(),
                label(config, "name", lang),
                label(config, "description", lang),
                verdict.status().name(),
                ruleDtos,
                explanation != null ? explanation : deterministicExplanation(verdict, lang));
    }

    private String explain(ServiceConfig config, Verdict verdict, String lang) {
        var request = new AiClient.ExplainRequest(
                label(config, "name", lang),
                config.corpusRef(),
                verdict.status().name(),
                reasonsWithStatus(verdict, RuleStatus.PASS, lang),
                reasonsWithStatus(verdict, RuleStatus.FAIL, lang),
                reasonsWithStatus(verdict, RuleStatus.MISSING_DATA, lang),
                lang);
        return aiClient.explainVerdict(request);
    }

    /** If the AI layer is down, the citizen still gets the exact deterministic reasons. */
    private String deterministicExplanation(Verdict verdict, String lang) {
        List<String> failed = reasonsWithStatus(verdict, RuleStatus.FAIL, lang);
        List<String> missing = reasonsWithStatus(verdict, RuleStatus.MISSING_DATA, lang);

        return switch (verdict.status()) {
            case ELIGIBLE -> lang.equals("hi")
                    ? "आप सभी पात्रता शर्तें पूरी करते हैं।"
                    : "You meet all the eligibility conditions.";
            case NOT_ELIGIBLE -> String.join(" ", failed);
            case NEEDS_INFO -> String.join(" ", missing);
        };
    }

    private List<String> reasonsWithStatus(Verdict verdict, RuleStatus status, String lang) {
        return verdict.ruleResults().stream()
                .filter(r -> r.status() == status)
                .map(r -> lang.equals("hi") ? r.rule().reasonHi() : r.rule().reasonEn())
                .toList();
    }

    private VerdictResponse.RuleResultDto toDto(RuleResult result, String lang) {
        return new VerdictResponse.RuleResultDto(
                result.rule().field(),
                result.rule().op(),
                result.rule().value() == null ? null : result.rule().value().toString(),
                result.actualValue(),
                result.status().name(),
                lang.equals("hi") ? result.rule().reasonHi() : result.rule().reasonEn());
    }

    private String label(ServiceConfig config, String key, String lang) {
        // Fall back to English when a translation is missing — never break the page over a label.
        String localized = config.labels().get(key + "_" + lang);
        return localized != null ? localized : config.labels().get(key + "_en");
    }

    private int rank(String verdict) {
        return switch (verdict) {
            case "ELIGIBLE" -> 0;
            case "NEEDS_INFO" -> 1;
            default -> 2;
        };
    }

    // --- Redis cache-aside; the cache being down must never break eligibility ---

    private VerdictResponse readCache(String key) {
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, VerdictResponse.class);
        } catch (Exception e) {
            log.warn("Redis read failed, computing fresh: {}", e.getMessage());
            return null;
        }
    }

    private void writeCache(String key, VerdictResponse response) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(response), verdictTtl);
        } catch (Exception e) {
            log.warn("Redis write failed, continuing without cache: {}", e.getMessage());
        }
    }
}
