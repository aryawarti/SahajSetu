package com.sahajsetu.eligibility.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.sahajsetu.eligibility.config.ServiceConfig.Rule;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The generic, deterministic rule evaluator — the heart of the config-driven engine.
 *
 * It knows a small vocabulary of operators (==, !=, <, <=, >, >=, in, exists) and
 * nothing about any specific government service. Rules arrive as data, the profile
 * arrives as data, and the same code evaluates every service on the platform.
 *
 * Three outcomes per rule:
 *   PASS         — the profile satisfies the rule
 *   FAIL         — the profile provably violates the rule
 *   MISSING_DATA — we can't tell yet, because the profile lacks the field
 *
 * FAIL and MISSING_DATA are deliberately different: "your income is too high" and
 * "we don't know your income yet" must lead to different verdicts (NOT_ELIGIBLE vs
 * NEEDS_INFO) and different advice to the citizen.
 */
@Component
public class RuleEvaluator {

    public enum RuleStatus { PASS, FAIL, MISSING_DATA }

    public enum VerdictStatus { ELIGIBLE, NOT_ELIGIBLE, NEEDS_INFO }

    public record RuleResult(Rule rule, RuleStatus status, String actualValue) {}

    public record Verdict(VerdictStatus status, List<RuleResult> ruleResults) {}

    public Verdict evaluate(List<Rule> rules, Map<String, String> profile) {
        List<RuleResult> results = new ArrayList<>();
        for (Rule rule : rules) {
            results.add(evaluateRule(rule, profile));
        }

        // One provable violation → not eligible. Otherwise any unknown → needs info.
        boolean anyFail = results.stream().anyMatch(r -> r.status() == RuleStatus.FAIL);
        boolean anyMissing = results.stream().anyMatch(r -> r.status() == RuleStatus.MISSING_DATA);

        VerdictStatus status = anyFail ? VerdictStatus.NOT_ELIGIBLE
                : anyMissing ? VerdictStatus.NEEDS_INFO
                : VerdictStatus.ELIGIBLE;

        return new Verdict(status, results);
    }

    private RuleResult evaluateRule(Rule rule, Map<String, String> profile) {
        String actual = profile.get(rule.field());

        if ("exists".equals(rule.op())) {
            boolean present = actual != null && !actual.isBlank();
            // A failed "exists" is by definition missing data, never a hard FAIL.
            return new RuleResult(rule, present ? RuleStatus.PASS : RuleStatus.MISSING_DATA, actual);
        }

        if (actual == null || actual.isBlank()) {
            return new RuleResult(rule, RuleStatus.MISSING_DATA, null);
        }

        boolean satisfied = switch (rule.op()) {
            case "==" -> equalsCoerced(actual, rule.value());
            case "!=" -> !equalsCoerced(actual, rule.value());
            case "<", "<=", ">", ">=" -> compareNumeric(actual, rule.value(), rule.op());
            case "in" -> containedIn(actual, rule.value());
            default -> throw new IllegalArgumentException("Unknown rule operator: " + rule.op());
        };

        return new RuleResult(rule, satisfied ? RuleStatus.PASS : RuleStatus.FAIL, actual);
    }

    /** Profile values are stored as strings; coerce to the type the rule's value has. */
    private boolean equalsCoerced(String actual, JsonNode expected) {
        if (expected.isBoolean()) {
            return Boolean.parseBoolean(actual.trim()) == expected.booleanValue();
        }
        if (expected.isNumber()) {
            Double actualNumber = tryParseNumber(actual);
            return actualNumber != null && actualNumber == expected.doubleValue();
        }
        return actual.trim().equalsIgnoreCase(expected.asText().trim());
    }

    private boolean compareNumeric(String actual, JsonNode expected, String op) {
        Double actualNumber = tryParseNumber(actual);
        if (actualNumber == null || !expected.isNumber()) {
            // Can't compare non-numbers; treat as a violation rather than guessing.
            return false;
        }
        double e = expected.doubleValue();
        return switch (op) {
            case "<"  -> actualNumber < e;
            case "<=" -> actualNumber <= e;
            case ">"  -> actualNumber > e;
            case ">=" -> actualNumber >= e;
            default -> false;
        };
    }

    private boolean containedIn(String actual, JsonNode expectedList) {
        if (!expectedList.isArray()) {
            return false;
        }
        for (JsonNode item : expectedList) {
            if (actual.trim().equalsIgnoreCase(item.asText().trim())) {
                return true;
            }
        }
        return false;
    }

    private Double tryParseNumber(String value) {
        try {
            // Citizens (and OCR) write incomes like "2,50,000" — strip separators first.
            return Double.parseDouble(value.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
