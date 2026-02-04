package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;
import java.time.Instant;

public record ChatCacheEntry(
    String messageHash,
    String originalMessage,
    String response,
    String agentType,
    int tokensUsed,
    Instant cachedAt,
    long hitCount
) implements Serializable {
}
