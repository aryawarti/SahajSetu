package com.sahajsetu.document.intelligence;

/**
 * Turns a document image/PDF into raw text.
 * Interface so the engine is swappable: Tesseract locally today, a cloud OCR
 * (e.g. Google Vision) as one new adapter class tomorrow.
 */
public interface OcrEngine {

    /**
     * @param content  the file bytes
     * @param filename used to detect the file kind (plain .txt files skip OCR entirely)
     * @return the extracted raw text (may be empty, never null)
     */
    String extractText(byte[] content, String filename);
}
