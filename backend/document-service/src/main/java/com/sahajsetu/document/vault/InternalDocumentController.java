package com.sahajsetu.document.vault;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Service-to-service endpoint (internal token, not citizen JWT):
 * eligibility-service asks which document types a citizen has, to build the
 * have/missing checklist.
 */
@RestController
@RequestMapping("/internal/documents")
public class InternalDocumentController {

    private final DocumentRepository repository;

    public InternalDocumentController(DocumentRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/{citizenId}/types")
    public List<String> processedTypes(@PathVariable UUID citizenId) {
        return repository.findByCitizenIdAndStatus(citizenId, Document.Status.PROCESSED).stream()
                .map(Document::getType)
                .distinct()
                .toList();
    }
}
