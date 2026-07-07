package com.sahajsetu.eligibility.i18n;

import org.springframework.stereotype.Component;

/**
 * The single point of control for the active language (spec §11.5).
 *
 * Today: the frontend sends the user's explicit choice as a header. Tomorrow: region-based
 * auto-detection — change ONLY this class, and the whole app follows, because every
 * text-rendering edge asks the resolver instead of hardcoding a language.
 *
 * Core logic (rule evaluation, verdicts) never sees the language — it is applied only
 * when choosing which label/reason string to render and when instructing the LLM.
 */
@Component
public class LanguageResolver {

    public static final String HEADER = "X-Language";
    private static final String DEFAULT = "en";

    public String resolve(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return DEFAULT;
        }
        String lang = headerValue.trim().toLowerCase();
        // UI/content languages curated so far. The AI can answer in more on the fly.
        return switch (lang) {
            case "en", "hi" -> lang;
            default -> DEFAULT;
        };
    }
}
