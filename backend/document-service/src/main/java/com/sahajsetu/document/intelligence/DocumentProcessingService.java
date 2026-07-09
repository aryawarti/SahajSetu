package com.sahajsetu.document.intelligence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.document.events.DocumentProcessedEvent;
import com.sahajsetu.document.events.EventPublisher;
import com.sahajsetu.document.storage.FileStorage;
import com.sahajsetu.document.vault.Document;
import com.sahajsetu.document.vault.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * The async half of the upload flow (spec §10.2):
 *
 *   upload (fast, sync)              this worker (slow, async)
 *   ───────────────────              ─────────────────────────
 *   store file in MinIO       →      OCR → extract fields with confidence
 *   save metadata, PROCESSING →      save results, mark PROCESSED
 *   respond immediately        →      emit `document.processed` (Kafka)
 *
 * Phase 2 upgrade: the old direct REST call to identity-service is gone. We publish
 * one event; identity (profile merge), application (checklist re-check) and
 * notification services each react independently. This producer has no idea they exist.
 */
@Service
public class DocumentProcessingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessingService.class);

    private final DocumentRepository repository;
    private final FileStorage fileStorage;
    private final OcrEngine ocrEngine;
    private final FieldExtractor fieldExtractor;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public DocumentProcessingService(DocumentRepository repository,
                                     FileStorage fileStorage,
                                     OcrEngine ocrEngine,
                                     FieldExtractor fieldExtractor,
                                     EventPublisher eventPublisher,
                                     ObjectMapper objectMapper) {
        this.repository = repository;
        this.fileStorage = fileStorage;
        this.ocrEngine = ocrEngine;
        this.fieldExtractor = fieldExtractor;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    @Async
    public void process(UUID documentId) {
        Document document = repository.findById(documentId).orElse(null);
        if (document == null) {
            log.error("Document {} vanished before processing", documentId);
            return;
        }

        try {
            byte[] content = fileStorage.retrieve(document.getStorageRef());
            String text = ocrEngine.extractText(content, document.getOriginalFilename());
            List<FieldExtractor.ExtractedField> fields = fieldExtractor.extract(text);

            double overallConfidence = fields.isEmpty() ? 0.0
                    : fields.stream().mapToDouble(FieldExtractor.ExtractedField::confidence).average().orElse(0.0);

            document.markProcessed(objectMapper.writeValueAsString(fields), overallConfidence);
            repository.save(document);
            log.info("Document {} processed: {} field(s) extracted", documentId, fields.size());

            eventPublisher.publish(DocumentProcessedEvent.of(
                    document.getCitizenId(), document.getId(), document.getType(),
                    document.getSource().name(), fields));
        } catch (Exception e) {
            // The citizen sees FAILED + the reason in their vault, and can re-upload.
            log.error("Processing failed for document {}: {}", documentId, e.getMessage());
            document.markFailed(e.getMessage());
            repository.save(document);
        }
    }
}
