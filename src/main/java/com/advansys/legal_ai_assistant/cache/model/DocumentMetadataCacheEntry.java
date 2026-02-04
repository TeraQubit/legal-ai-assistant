package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;
import java.time.Instant;

public record DocumentMetadataCacheEntry(
    String documentId,
    String filename,
    String contentType,
    long fileSize,
    Integer pageCount,
    Instant uploadedAt,
    String uploadedBy,
    String sessionId,
    Integer extractedTextLength,
    Integer chunkCount
) implements Serializable {
}
