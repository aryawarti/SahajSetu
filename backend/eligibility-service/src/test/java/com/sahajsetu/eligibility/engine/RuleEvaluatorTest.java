package com.sahajsetu.eligibility.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.eligibility.config.ServiceConfig.Rule;
import com.sahajsetu.eligibility.engine.RuleEvaluator.VerdictStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The engine is the product — these tests pin down its exact semantics.
 * Note there is no mention of any real government service here: the evaluator
 * is generic, which is the whole point.
 */
class RuleEvaluatorTest {

    private final ObjectMapper json = new ObjectMapper();
    private final RuleEvaluator evaluator = new RuleEvaluator();

    private Rule rule(String field, String op, String jsonValue) throws Exception {
        return new Rule(field, op, jsonValue == null ? null : json.readTree(jsonValue), "reason", "कारण");
    }

    @Test
    void eligibleWhenAllRulesPass() throws Exception {
        var rules = List.of(
                rule("annualIncome", "<", "250000"),
                rule("isStudent", "==", "true"),
                rule("category", "in", "[\"SC\",\"ST\",\"OBC\"]"));
        var profile = Map.of("annualIncome", "180000", "isStudent", "true", "category", "obc");

        assertEquals(VerdictStatus.ELIGIBLE, evaluator.evaluate(rules, profile).status());
    }

    @Test
    void notEligibleWhenAnyRuleProvablyFails() throws Exception {
        var rules = List.of(rule("annualIncome", "<", "250000"));
        var profile = Map.of("annualIncome", "300000");

        var verdict = evaluator.evaluate(rules, profile);
        assertEquals(VerdictStatus.NOT_ELIGIBLE, verdict.status());
        assertEquals(RuleEvaluator.RuleStatus.FAIL, verdict.ruleResults().get(0).status());
    }

    @Test
    void needsInfoWhenDataIsMissingButNothingFailed() throws Exception {
        var rules = List.of(
                rule("isStudent", "==", "true"),
                rule("annualIncome", "<", "250000"));
        var profile = Map.of("isStudent", "true"); // income unknown

        assertEquals(VerdictStatus.NEEDS_INFO, evaluator.evaluate(rules, profile).status());
    }

    @Test
    void hardFailBeatsMissingData() throws Exception {
        // Wrong category (FAIL) + unknown income (MISSING) → NOT_ELIGIBLE, not NEEDS_INFO.
        var rules = List.of(
                rule("category", "in", "[\"SC\",\"ST\"]"),
                rule("annualIncome", "<", "250000"));
        var profile = Map.of("category", "GEN");

        assertEquals(VerdictStatus.NOT_ELIGIBLE, evaluator.evaluate(rules, profile).status());
    }

    @Test
    void existsFailureIsMissingDataNotFail() throws Exception {
        var rules = List.of(rule("state", "exists", null));
        assertEquals(VerdictStatus.NEEDS_INFO, evaluator.evaluate(rules, Map.of()).status());
    }

    @Test
    void numbersWithIndianSeparatorsAreParsed() throws Exception {
        var rules = List.of(rule("annualIncome", "<", "250000"));
        var profile = Map.of("annualIncome", "2,40,000");

        assertEquals(VerdictStatus.ELIGIBLE, evaluator.evaluate(rules, profile).status());
    }

    @Test
    void stringComparisonIsCaseInsensitive() throws Exception {
        var rules = List.of(rule("state", "==", "\"Rajasthan\""));
        var profile = Map.of("state", "RAJASTHAN");

        assertEquals(VerdictStatus.ELIGIBLE, evaluator.evaluate(rules, profile).status());
    }
}
