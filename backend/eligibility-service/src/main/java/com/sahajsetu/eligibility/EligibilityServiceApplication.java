package com.sahajsetu.eligibility;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Eligibility Service — the config-driven engine at the center of SahajSetu.
 *
 * A "government service" here is a DATA OBJECT (a JSON config: rules, documents, steps,
 * form schema), never code. The engine below is a generic evaluator that behaves
 * identically for service #1 or #3,000. The litmus test: there is no
 * `if (serviceId == "...")` anywhere in this codebase.
 *
 * Decisions are DETERMINISTIC rule evaluations — auditable and correct. The LLM
 * (via the AI orchestrator) only phrases the explanation of a verdict; it never makes one.
 */
@SpringBootApplication
public class EligibilityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EligibilityServiceApplication.class, args);
    }
}
