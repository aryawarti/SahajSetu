package com.sahajsetu.eligibility.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Service-to-service catalog endpoint: the AI orchestrator fetches this list to give
 * the intent classifier its vocabulary of known services. Config-driven end to end —
 * drop in a new service config and the classifier knows about it on next refresh,
 * with no code change anywhere.
 */
@RestController
@RequestMapping("/internal/services")
public class InternalServicesController {

    public record CatalogEntry(String serviceId, String name, String description) {}

    private final ServiceConfigStore configStore;

    public InternalServicesController(ServiceConfigStore configStore) {
        this.configStore = configStore;
    }

    @GetMapping
    public List<CatalogEntry> catalog() {
        return configStore.getAll().stream()
                .map(config -> new CatalogEntry(
                        config.serviceId(),
                        config.labels().get("name_en"),
                        config.labels().get("description_en")))
                .toList();
    }
}
