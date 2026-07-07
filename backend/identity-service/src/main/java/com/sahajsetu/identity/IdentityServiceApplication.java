package com.sahajsetu.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Identity & Profile Service.
 *
 * Owns two things:
 *  1. Authentication — register/login with JWT, passwords hashed with BCrypt.
 *  2. The citizen profile — structured fields (name, dob, income, ...) derived from
 *     documents. Every field carries its source, a confidence score and a verified flag,
 *     so downstream services (eligibility) know how much to trust each value.
 *
 * This service answers the question: "who is this citizen and what do we know about them?"
 */
@SpringBootApplication
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }
}
