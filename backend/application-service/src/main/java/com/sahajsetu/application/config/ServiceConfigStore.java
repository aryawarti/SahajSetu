package com.sahajsetu.application.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * This service's view of the same config files the eligibility engine reads —
 * it only cares about the lifecycle-relevant slice: required documents, deadline,
 * and which document type a service issues (for cross-application blocking).
 * Unknown fields are ignored, so both services evolve independently off one file.
 */
@Component
public class ServiceConfigStore {

    private static final Logger log = LoggerFactory.getLogger(ServiceConfigStore.class);

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ServiceConfig(
            String serviceId,
            Map<String, String> labels,
            List<RequiredDocument> requiredDocuments,
            String issuesDocumentType,
            LocalDate deadline
    ) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record RequiredDocument(
                String type,
                @JsonProperty("name_en") String nameEn,
                @JsonProperty("name_hi") String nameHi
        ) {}

        public String name(String lang) {
            String localized = labels.get("name_" + lang);
            return localized != null ? localized : labels.get("name_en");
        }
    }

    private final Path configDir;
    private final ObjectMapper objectMapper;
    private final Map<String, ServiceConfig> configs = new ConcurrentHashMap<>();

    public ServiceConfigStore(@Value("${sahajsetu.config-dir}") String configDir,
                              ObjectMapper objectMapper) {
        this.configDir = Path.of(configDir);
        this.objectMapper = objectMapper.copy()
                .findAndRegisterModules();   // LocalDate support
    }

    @PostConstruct
    public void loadAll() throws IOException {
        if (!Files.isDirectory(configDir)) {
            log.warn("Service-config directory {} not found", configDir);
            return;
        }
        try (Stream<Path> files = Files.list(configDir)) {
            files.filter(p -> p.toString().endsWith(".json")).forEach(this::loadOne);
        }
        log.info("Loaded {} service config(s): {}", configs.size(), configs.keySet());
    }

    private void loadOne(Path file) {
        try {
            ServiceConfig config = objectMapper.readValue(file.toFile(), ServiceConfig.class);
            configs.put(config.serviceId(), config);
        } catch (IOException e) {
            log.error("Skipping invalid service config {}: {}", file, e.getMessage());
        }
    }

    public Collection<ServiceConfig> getAll() {
        return configs.values();
    }

    public ServiceConfig get(String serviceId) {
        ServiceConfig config = configs.get(serviceId);
        if (config == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Unknown government service: " + serviceId);
        }
        return config;
    }

    /** Which service issues documents of this type? (e.g. income_certificate → income-certificate) */
    public Optional<ServiceConfig> findIssuerOf(String documentType) {
        return configs.values().stream()
                .filter(c -> documentType.equalsIgnoreCase(c.issuesDocumentType()))
                .findFirst();
    }
}
