package com.sahajsetu.document.intelligence;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls structured profile fields out of raw OCR text using labeled-pattern matching
 * ("Name: Ramesh Kumar", "Annual Income: Rs 1,80,000", ...).
 *
 * Every extracted field carries a confidence score. A tightly labeled match scores
 * high; a looser match scores low — and low-confidence fields are flagged for the
 * citizen to confirm before eligibility trusts them (confirm-before-trust, spec §5.6).
 *
 * Deliberately regex-based and transparent for Phase 1: you can point at the exact
 * pattern that produced a value. An ML/LLM extractor can replace this class later
 * behind the same signature.
 */
@Component
public class FieldExtractor {

    public record ExtractedField(String key, String value, double confidence) {}

    /** One extraction recipe: profile field key ← first matching pattern. */
    private record Recipe(String fieldKey, Pattern pattern, double confidence) {}

    private static final List<Recipe> RECIPES = List.of(
            // Identity basics — labels as they commonly appear on Indian documents.
            recipe("name", "(?:name|नाम)\\s*[:\\-]\\s*([A-Za-z][A-Za-z .]{2,50})", 0.85),
            recipe("fatherName", "(?:father(?:'s)?\\s*name|s/o|पिता)\\s*[:\\-]\\s*([A-Za-z][A-Za-z .]{2,50})", 0.8),
            recipe("dob", "(?:date\\s*of\\s*birth|dob|जन्म\\s*तिथि)\\s*[:\\-]\\s*([0-3]?\\d[/-][01]?\\d[/-](?:19|20)\\d{2})", 0.9),
            recipe("gender", "(?:gender|sex|लिंग)\\s*[:\\-]\\s*(male|female|other|पुरुष|महिला)", 0.85),

            // Address & state
            recipe("address", "(?:address|पता)\\s*[:\\-]\\s*([^\\n]{10,120})", 0.7),
            recipe("state", "(?:state|राज्य)\\s*[:\\-]\\s*([A-Za-z ]{3,30})", 0.8),

            // Income — the field a wrong OCR read must never silently decide (kept at
            // 0.75, below the 0.8 trust threshold, so the citizen always confirms it).
            recipe("annualIncome", "(?:annual\\s*(?:family\\s*)?income|वार्षिक\\s*आय)\\s*[:\\-]?\\s*(?:rs\\.?|₹|inr)?\\s*([\\d,]{4,12})", 0.75),

            // Category & IDs
            recipe("category", "(?:category|caste|वर्ग|जाति)\\s*[:\\-]\\s*(SC|ST|OBC|GEN(?:ERAL)?|EWS)", 0.85),
            recipe("aadhaarNumber", "\\b(\\d{4}\\s?\\d{4}\\s?\\d{4})\\b", 0.7),

            // Education / banking (used by scholarship-type services)
            recipe("courseName", "(?:course|पाठ्यक्रम)\\s*[:\\-]\\s*([^\\n]{2,60})", 0.75),
            recipe("instituteName", "(?:institute|college|school|संस्थान)\\s*[:\\-]\\s*([^\\n]{3,80})", 0.75),
            recipe("bankAccount", "(?:account\\s*(?:no|number)|खाता\\s*संख्या)\\s*[:\\-]\\s*(\\d{9,18})", 0.8),
            recipe("ifsc", "\\b([A-Z]{4}0[A-Z0-9]{6})\\b", 0.85)
    );

    private static Recipe recipe(String key, String regex, double confidence) {
        return new Recipe(key, Pattern.compile(regex, Pattern.CASE_INSENSITIVE), confidence);
    }

    public List<ExtractedField> extract(String ocrText) {
        List<ExtractedField> fields = new ArrayList<>();
        if (ocrText == null || ocrText.isBlank()) {
            return fields;
        }

        for (Recipe recipe : RECIPES) {
            Matcher matcher = recipe.pattern().matcher(ocrText);
            if (matcher.find()) {
                String value = matcher.group(1).trim();
                fields.add(new ExtractedField(recipe.fieldKey(), value, recipe.confidence()));
            }
        }
        return fields;
    }
}
