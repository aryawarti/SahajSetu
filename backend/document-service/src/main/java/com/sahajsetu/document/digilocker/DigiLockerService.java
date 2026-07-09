package com.sahajsetu.document.digilocker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahajsetu.document.events.DocumentProcessedEvent;
import com.sahajsetu.document.events.EventPublisher;
import com.sahajsetu.document.intelligence.FieldExtractor.ExtractedField;
import com.sahajsetu.document.storage.FileStorage;
import com.sahajsetu.document.vault.Document;
import com.sahajsetu.document.vault.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The VERIFIED document lane (spec §10.3) — DigiLocker.
 *
 * ┌─ IMPORTANT: SANDBOX SIMULATOR ─────────────────────────────────────────────┐
 * │ Production DigiLocker API access is gated to registered organizations      │
 * │ (API Setu partner onboarding). This class implements the full flow —       │
 * │ consent → fetch → verified structured fields → document.processed event —  │
 * │ against a built-in simulator that returns specimen data. Swapping in the   │
 * │ real API touches ONLY this class (adapter pattern, spec §5.3): replace     │
 * │ fetchFromIssuer() with real OAuth2 + API calls; everything downstream      │
 * │ (events, profile trust, UI) is already wired for it.                       │
 * └─────────────────────────────────────────────────────────────────────────────┘
 *
 * Why this lane matters: no OCR, no confidence guessing — fields arrive
 * machine-readable from the issuer, so they land in the profile as
 * source=DIGILOCKER, confidence=1.0, verified=true (top of the trust order).
 */
@Service
public class DigiLockerService {

    private static final Logger log = LoggerFactory.getLogger(DigiLockerService.class);

    public record AvailableDocument(String type, String nameEn, String nameHi) {}

    /** What the (simulated) locker can issue. Real API: this comes from the issuer list. */
    public static final List<AvailableDocument> AVAILABLE = List.of(
            new AvailableDocument("aadhaar", "Aadhaar Card (UIDAI)", "आधार कार्ड (UIDAI)"),
            new AvailableDocument("pan", "PAN Card (Income Tax Dept.)", "पैन कार्ड (आयकर विभाग)"),
            new AvailableDocument("marksheet", "Class XII Marksheet (CBSE)", "कक्षा 12 अंकतालिका (CBSE)"),
            new AvailableDocument("caste_certificate", "Caste Certificate (State Govt.)", "जाति प्रमाण पत्र (राज्य सरकार)"));

    private final DocumentRepository repository;
    private final FileStorage fileStorage;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public DigiLockerService(DocumentRepository repository,
                             FileStorage fileStorage,
                             EventPublisher eventPublisher,
                             ObjectMapper objectMapper) {
        this.repository = repository;
        this.fileStorage = fileStorage;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    /**
     * Called after the citizen grants consent in the UI. For each requested type:
     * create a verified vault entry + publish the same event the OCR lane publishes —
     * consumers can't tell the lanes apart except by the trust level they carry.
     */
    @Transactional
    public List<Document> fetch(UUID citizenId, String citizenName, List<String> types) {
        List<Document> created = new ArrayList<>();

        for (String type : types) {
            if (AVAILABLE.stream().noneMatch(d -> d.type().equals(type))) {
                log.warn("Ignoring unavailable DigiLocker type '{}'", type);
                continue;
            }

            List<ExtractedField> fields = fetchFromIssuer(type, citizenName);

            // Keep the vault consistent: store the verified data as a small JSON
            // artifact so listing/downloading works exactly like uploaded files.
            String objectKey = "%s/digilocker-%s-%s.json".formatted(citizenId, type, UUID.randomUUID());
            byte[] content = toJsonBytes(type, fields);
            fileStorage.store(objectKey, content, "application/json");

            Document document = new Document(citizenId, type,
                    "DigiLocker - " + type + ".json", objectKey, Document.Source.DIGILOCKER);
            document.markProcessed(toJson(fields), 1.0);   // issuer-verified: full confidence
            document = repository.save(document);
            created.add(document);

            eventPublisher.publish(DocumentProcessedEvent.of(
                    citizenId, document.getId(), type, Document.Source.DIGILOCKER.name(), fields));
        }

        log.info("DigiLocker fetch for citizen {}: {} verified document(s)", citizenId, created.size());
        return created;
    }

    /**
     * SIMULATOR: specimen data per document type, personalized with the citizen's
     * registered name. Real implementation: OAuth2 token → issuer API → parse the
     * signed XML/JSON the issuer returns.
     */
    private List<ExtractedField> fetchFromIssuer(String type, String citizenName) {
        String name = (citizenName == null || citizenName.isBlank()) ? "Demo Citizen" : citizenName;
        return switch (type) {
            case "aadhaar" -> List.of(
                    new ExtractedField("name", name, 1.0),
                    new ExtractedField("dob", "15/08/2002", 1.0),
                    new ExtractedField("gender", "Male", 1.0),
                    new ExtractedField("address", "12 Gandhi Nagar, Malviya Marg, Jaipur 302017", 1.0),
                    new ExtractedField("state", "Rajasthan", 1.0),
                    new ExtractedField("aadhaarNumber", "9999 8888 7777", 1.0));
            case "pan" -> List.of(
                    new ExtractedField("name", name, 1.0),
                    new ExtractedField("panNumber", "ABCDE1234F", 1.0),
                    new ExtractedField("dob", "15/08/2002", 1.0));
            case "marksheet" -> List.of(
                    new ExtractedField("name", name, 1.0),
                    new ExtractedField("fatherName", "Rajesh Kumar", 1.0),
                    new ExtractedField("courseName", "Senior Secondary (Class 12), Science", 1.0));
            case "caste_certificate" -> List.of(
                    new ExtractedField("name", name, 1.0),
                    new ExtractedField("category", "OBC", 1.0));
            default -> List.of();
        };
    }

    private byte[] toJsonBytes(String type, List<ExtractedField> fields) {
        return toJson(Map.of("issuer", "DigiLocker (simulated sandbox)",
                "documentType", type, "verifiedFields", fields))
                .getBytes(StandardCharsets.UTF_8);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
