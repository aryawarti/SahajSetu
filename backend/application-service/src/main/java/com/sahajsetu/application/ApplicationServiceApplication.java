package com.sahajsetu.application;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Application Service — owns Mode 2, the stateful guided journey (spec §7.5).
 *
 * Where the Eligibility Service answers "COULD I get this?" (stateless, recomputed
 * on demand), this service answers "how is MY application going?" — long-lived
 * entities with a status timeline, a live document checklist, cross-application
 * blocking ("scholarship needs the income certificate first") and deadlines.
 *
 * Assist-only still applies: the citizen submits on the official channel themselves
 * and then tells us ("I submitted it") — we track and remind, never impersonate.
 *
 * Events: consumes `document.processed` (re-check checklists);
 * emits `application.status.changed` and `application.deadline.approaching`.
 */
@SpringBootApplication
@EnableScheduling   // daily deadline sweep
public class ApplicationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApplicationServiceApplication.class, args);
    }
}
