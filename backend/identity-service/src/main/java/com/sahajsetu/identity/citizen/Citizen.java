package com.sahajsetu.identity.citizen;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** A registered user of the platform. Credentials only — profile data lives in ProfileField. */
@Entity
@Table(name = "citizens")
public class Citizen {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    /** BCrypt hash — the raw password is never stored anywhere. */
    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Citizen() {
        // JPA needs a no-args constructor
    }

    public Citizen(String email, String passwordHash, String fullName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public Instant getCreatedAt() { return createdAt; }
}
