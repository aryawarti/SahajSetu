package com.sahajsetu.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * AI Orchestrator — the only service that talks to an LLM, and it is stateless.
 *
 * Division of labor (spec §5.5): deterministic services make DECISIONS; this service
 * does the LANGUAGE work — phrasing eligibility explanations and answering questions,
 * always grounded via RAG in the curated official corpus.
 *
 * Its most important behavior is what it REFUSES to do: if retrieval finds nothing
 * relevant above the similarity threshold, it declines honestly instead of letting
 * the LLM invent government rules (retrieval-confidence gating, spec §7.6).
 */
@SpringBootApplication
@EnableAsync   // corpus ingestion runs in the background after startup
public class AiOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiOrchestratorApplication.class, args);
    }
}
