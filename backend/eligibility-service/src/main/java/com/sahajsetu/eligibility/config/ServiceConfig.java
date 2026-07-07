package com.sahajsetu.eligibility.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/**
 * A government service, modeled entirely as data (spec §8 of the architecture doc).
 * Parsed from a JSON file in the service-configs directory.
 *
 * Records keep this immutable: configs are loaded once and shared across threads.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ServiceConfig(
        String serviceId,
        String domain,
        Map<String, String> labels,
        List<Rule> eligibilityRules,
        List<RequiredDocument> requiredDocuments,
        List<ProcessStep> processSteps,
        List<FormField> formSchema,
        Map<String, String> submission,
        String corpusRef
) {

    /**
     * One eligibility rule, e.g. { "field": "annualIncome", "op": "<", "value": 250000 }.
     * `value` stays a JsonNode because it can be a number, string, boolean or list —
     * the evaluator coerces types at evaluation time.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rule(
            String field,
            String op,
            JsonNode value,
            @JsonProperty("reason_en") String reasonEn,
            @JsonProperty("reason_hi") String reasonHi
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RequiredDocument(
            String type,
            @JsonProperty("name_en") String nameEn,
            @JsonProperty("name_hi") String nameHi
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProcessStep(
            int step,
            @JsonProperty("text_en") String textEn,
            @JsonProperty("text_hi") String textHi
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FormField(
            String key,
            @JsonProperty("label_en") String labelEn,
            @JsonProperty("label_hi") String labelHi,
            String type,
            String profileField,
            boolean required
    ) {}
}
