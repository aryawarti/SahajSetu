package com.sahajsetu.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notification Service — a pure event consumer (spec §9.3).
 *
 * It produces nothing and is called by no other service; it just listens to the
 * event backbone and turns domain events into a human-readable feed:
 *
 *   document.processed               → "Your income proof was processed ✓"
 *   application.status.changed       → "Income Certificate is now READY TO SUBMIT"
 *   application.deadline.approaching → "Scholarship deadline in 6 days"
 *
 * The producers don't know this service exists — delete it and nothing else breaks;
 * add an SMS/email channel and nothing else changes. That asymmetry is the whole
 * argument for the event-driven design.
 */
@SpringBootApplication
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
