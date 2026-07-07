package com.sahajsetu.eligibility.engine.dto;

import java.util.List;

/** What the citizen sees for one service: the verdict, the why, and the plain-language explanation. */
public record VerdictResponse(
        String serviceId,
        String name,
        String description,
        String verdict,               // ELIGIBLE | NOT_ELIGIBLE | NEEDS_INFO
        List<RuleResultDto> rules,
        String explanation            // AI-phrased, grounded; falls back to rule reasons if AI is down
) {
    public record RuleResultDto(
            String field,
            String op,
            String expected,
            String actual,
            String status,            // PASS | FAIL | MISSING_DATA
            String reason             // already in the citizen's language
    ) {}
}
