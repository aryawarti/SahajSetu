package com.sahajsetu.document.vault;

import java.time.Instant;
import java.util.UUID;

public record DocumentDto(
        UUID id,
        String type,
        String filename,
        String source,
        String status,
        double confidence,
        String failureReason,
        Instant uploadedAt
) {
    public static DocumentDto from(Document d) {
        return new DocumentDto(
                d.getId(), d.getType(), d.getOriginalFilename(),
                d.getSource().name(), d.getStatus().name(),
                d.getConfidence(), d.getFailureReason(), d.getUploadedAt());
    }
}
