package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;
import java.time.Instant;

public record EmbeddingCacheEntry(
    String documentId,
    int chunkIndex,
    String chunkText,
    float[] embedding,
    String embeddingModel,
    Instant cachedAt
) implements Serializable {
}
