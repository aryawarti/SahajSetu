package com.sahajsetu.document.vault;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByCitizenIdOrderByUploadedAtDesc(UUID citizenId);

    /** Tenant isolation: lookups are always scoped by citizenId too. */
    Optional<Document> findByIdAndCitizenId(UUID id, UUID citizenId);

    List<Document> findByCitizenIdAndStatus(UUID citizenId, Document.Status status);
}
