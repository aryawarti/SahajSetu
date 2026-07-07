package com.sahajsetu.eligibility.journey;

import com.sahajsetu.eligibility.clients.DocumentClient;
import com.sahajsetu.eligibility.config.ServiceConfig;
import com.sahajsetu.eligibility.config.ServiceConfigStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Personalized document checklist: what the service requires (config) crossed with
 * what the citizen already has in the vault (document-service).
 *
 * Lives in eligibility-service for Phase 1 because it is pure config-driven engine work.
 * // PHASE-2: moves to the Application Service, which owns the stateful guided journey
 * // and re-checks blocked checklists when `document.processed` events arrive.
 */
@Service
public class ChecklistService {

    public record ChecklistItem(String type, String name, boolean have) {}

    public record Checklist(String serviceId, List<ChecklistItem> items, boolean complete) {}

    private final ServiceConfigStore configStore;
    private final DocumentClient documentClient;

    public ChecklistService(ServiceConfigStore configStore, DocumentClient documentClient) {
        this.configStore = configStore;
        this.documentClient = documentClient;
    }

    public Checklist build(UUID citizenId, String serviceId, String lang) {
        ServiceConfig config = configStore.get(serviceId);

        Set<String> ownedTypes = documentClient.getProcessedDocumentTypes(citizenId).stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<ChecklistItem> items = config.requiredDocuments().stream()
                .map(doc -> new ChecklistItem(
                        doc.type(),
                        lang.equals("hi") ? doc.nameHi() : doc.nameEn(),
                        ownedTypes.contains(doc.type().toLowerCase())))
                .toList();

        boolean complete = items.stream().allMatch(ChecklistItem::have);
        return new Checklist(serviceId, items, complete);
    }
}
