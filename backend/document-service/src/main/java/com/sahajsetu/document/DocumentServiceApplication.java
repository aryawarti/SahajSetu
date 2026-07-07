package com.sahajsetu.document;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Document Service — two jobs (spec §9.3):
 *
 *  1. The VAULT: files live in object storage (MinIO), metadata in Postgres.
 *     The database never stores file bytes, only references.
 *  2. DOCUMENT INTELLIGENCE: uploads go through async OCR + field extraction with
 *     confidence scores; extracted fields are pushed into the citizen's profile.
 *
 * Upload returns immediately with status PROCESSING — OCR is slow, so it runs on a
 * background worker (@EnableAsync). // PHASE-2: completion is announced with a Kafka
 * `document.processed` event instead of a direct REST call to identity-service.
 */
@SpringBootApplication
@EnableAsync
public class DocumentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentServiceApplication.class, args);
    }
}
