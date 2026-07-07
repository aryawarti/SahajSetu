package com.sahajsetu.document.intelligence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * OCR via the Tesseract command line.
 *
 * Why shell out instead of a Java binding (tess4j)? Fewer native-library headaches,
 * trivially debuggable (run the same command by hand), and easy to explain. The
 * binary is installed in the service's Docker image.
 *
 * Plain .txt files skip OCR — handy for demos with the sample documents in
 * infra/sample-documents/ and for testing extraction logic in isolation.
 */
@Component
public class TesseractOcrEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(TesseractOcrEngine.class);

    private final String tesseractPath;

    public TesseractOcrEngine(@Value("${sahajsetu.ocr.tesseract-path}") String tesseractPath) {
        this.tesseractPath = tesseractPath;
    }

    @Override
    public String extractText(byte[] content, String filename) {
        if (filename != null && filename.toLowerCase().endsWith(".txt")) {
            return new String(content, StandardCharsets.UTF_8);
        }
        return runTesseract(content);
    }

    private String runTesseract(byte[] content) {
        Path input = null;
        Path outputBase = null;
        try {
            input = Files.createTempFile("sahajsetu-ocr-", ".img");
            Files.write(input, content);
            outputBase = Files.createTempFile("sahajsetu-ocr-out-", "");

            // tesseract <input> <output-base>  → writes <output-base>.txt
            Process process = new ProcessBuilder(
                    tesseractPath, input.toString(), outputBase.toString(), "-l", "eng")
                    .redirectErrorStream(true)
                    .start();

            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("OCR timed out after 60s");
            }
            if (process.exitValue() != 0) {
                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                throw new IllegalStateException("Tesseract failed: " + output);
            }

            return Files.readString(Path.of(outputBase + ".txt"), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("OCR failed: {}", e.getMessage());
            throw new IllegalStateException("OCR failed: " + e.getMessage(), e);
        } finally {
            deleteQuietly(input);
            deleteQuietly(outputBase);
            if (outputBase != null) {
                deleteQuietly(Path.of(outputBase + ".txt"));
            }
        }
    }

    private void deleteQuietly(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (Exception ignored) {
                // temp-file cleanup only
            }
        }
    }
}
