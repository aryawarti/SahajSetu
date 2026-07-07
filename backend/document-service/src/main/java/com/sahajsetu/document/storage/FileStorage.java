package com.sahajsetu.document.storage;

/**
 * Where file bytes live. The service talks to this interface only, so the storage
 * backend (MinIO today, S3/GCS tomorrow) is swappable without touching business logic —
 * the same adapter discipline used for document sources (spec §5.3).
 */
public interface FileStorage {

    /** Stores the content and returns the storage reference (object key). */
    String store(String objectKey, byte[] content, String contentType);

    byte[] retrieve(String objectKey);
}
