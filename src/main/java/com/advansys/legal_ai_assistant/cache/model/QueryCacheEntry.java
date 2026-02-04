package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;
import java.time.Instant;

public record QueryCacheEntry(
    String queryHash,
    String normalizedQuery,
    String response,
    String category,
    Instant cachedAt,
    long hitCount,
    Instant lastHitAt
) implements Serializable {
}
