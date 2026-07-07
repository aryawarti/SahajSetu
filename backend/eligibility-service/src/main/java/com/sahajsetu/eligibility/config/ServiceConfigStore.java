package com.sahajsetu.eligibility.config;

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
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Loads every *.json file in the service-configs directory at startup.
 *
 * Phase 1 keeps configs as versioned files in the repo — reviewable like code, deployed
 * like data. Phase 2 moves them to Postgres with an admin API and a
 * `service.config.changed` event for cache invalidation.
 *
 * Adding a government service = dropping a file here. The engine never changes.
 */
@Component
public class ServiceConfigStore {

    private static final Logger log = LoggerFactory.getLogger(ServiceConfigStore.class);

    private final Path configDir;
    private final ObjectMapper objectMapper;
    private final Map<String, ServiceConfig> configs = new ConcurrentHashMap<>();

    public ServiceConfigStore(@Value("${sahajsetu.config-dir}") String configDir,
                              ObjectMapper objectMapper) {
        this.configDir = Path.of(configDir);
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void loadAll() throws IOException {
        if (!Files.isDirectory(configDir)) {
            log.warn("Service-config directory {} not found — no services loaded", configDir);
            return;
        }
        try (Stream<Path> files = Files.list(configDir)) {
            files.filter(p -> p.toString().endsWith(".json")).forEach(this::loadOne);
        }
        log.info("Loaded {} government service config(s): {}", configs.size(), configs.keySet());
    }

    private void loadOne(Path file) {
        try {
            ServiceConfig config = objectMapper.readValue(file.toFile(), ServiceConfig.class);
            configs.put(config.serviceId(), config);
        } catch (IOException e) {
            // A malformed config must not take the whole service down — log and skip.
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
}
