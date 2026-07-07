package com.sahajsetu.ai.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Ingests every corpus/*.md file at startup: split into chunks → wrap as Spring AI
 * Documents (metadata carries the corpusRef) → VectorStore.add() embeds and stores them
 * in pgvector. The filename (minus .md) is the corpusRef that service configs point at.
 *
 * Adding a government service = dropping a config JSON + a corpus .md file.
 * This ingestor is what makes the corpus half of that promise true.
 *
 * Runs async after startup so a slow/absent Ollama never blocks the service from
 * booting; an already-ingested corpus is skipped (idempotent restarts).
 */
@Component
public class CorpusIngestor {

    private static final Logger log = LoggerFactory.getLogger(CorpusIngestor.class);

    /** Metadata key on every chunk — used for filtered retrieval and idempotency. */
    public static final String META_CORPUS_REF = "corpusRef";

    /** ~1 paragraph-sized chunks keep retrieval precise without losing local context. */
    private static final int MAX_CHUNK_CHARS = 900;

    private final Path corpusDir;
    private final VectorStore vectorStore;
    private final JdbcTemplate jdbc;

    public CorpusIngestor(@Value("${sahajsetu.corpus-dir}") String corpusDir,
                          VectorStore vectorStore,
                          JdbcTemplate jdbc) {
        this.corpusDir = Path.of(corpusDir);
        this.vectorStore = vectorStore;
        this.jdbc = jdbc;
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void ingestAll() {
        if (!Files.isDirectory(corpusDir)) {
            log.warn("Corpus directory {} not found — assistant will decline all questions", corpusDir);
            return;
        }
        try (Stream<Path> files = Files.list(corpusDir)) {
            files.filter(p -> p.toString().endsWith(".md")).forEach(this::ingestOne);
        } catch (Exception e) {
            log.error("Corpus ingestion failed: {}", e.getMessage());
        }
    }

    private void ingestOne(Path file) {
        String corpusRef = file.getFileName().toString().replaceFirst("\\.md$", "");
        try {
            if (alreadyIngested(corpusRef)) {
                log.info("Corpus '{}' already ingested, skipping", corpusRef);
                return;
            }

            String text = Files.readString(file);
            List<Document> documents = chunk(text).stream()
                    .map(chunkText -> new Document(chunkText, Map.of(META_CORPUS_REF, (Object) corpusRef)))
                    .toList();

            vectorStore.add(documents);   // Spring AI embeds (Ollama) and inserts (pgvector)
            log.info("Ingested corpus '{}' ({} chunks)", corpusRef, documents.size());
        } catch (Exception e) {
            // Most likely Ollama isn't up or the model isn't pulled yet. Non-fatal:
            // gating simply declines questions until ingestion succeeds on next restart.
            log.error("Failed to ingest corpus '{}': {}", corpusRef, e.getMessage());
            removeCorpus(corpusRef);   // no half-ingested corpora
        }
    }

    /**
     * Spring AI's pgvector store keeps metadata as JSON — one small query gives us
     * restart idempotency without maintaining our own bookkeeping table.
     */
    private boolean alreadyIngested(String corpusRef) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM vector_store WHERE metadata->>'" + META_CORPUS_REF + "' = ?",
                Integer.class, corpusRef);
        return count != null && count > 0;
    }

    private void removeCorpus(String corpusRef) {
        try {
            jdbc.update("DELETE FROM vector_store WHERE metadata->>'" + META_CORPUS_REF + "' = ?", corpusRef);
        } catch (Exception cleanupError) {
            log.warn("Cleanup of corpus '{}' failed: {}", corpusRef, cleanupError.getMessage());
        }
    }

    /**
     * Splits on blank lines, then packs paragraphs into chunks of up to MAX_CHUNK_CHARS.
     * Simple, deterministic and good enough for curated docs. (Spring AI's
     * TokenTextSplitter is the drop-in upgrade when corpora get bigger/messier.)
     */
    private List<String> chunk(String text) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String paragraph : text.split("\\n\\s*\\n")) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (current.length() + trimmed.length() > MAX_CHUNK_CHARS && current.length() > 0) {
                chunks.add(current.toString().trim());
                current.setLength(0);
            }
            current.append(trimmed).append("\n\n");
        }
        if (current.length() > 0) {
            chunks.add(current.toString().trim());
        }
        return chunks;
    }
}
