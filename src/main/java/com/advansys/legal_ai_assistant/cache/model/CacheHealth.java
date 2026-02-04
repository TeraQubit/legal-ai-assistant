package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;

public record CacheHealth(
    boolean available,
    CacheStatistics statistics
) implements Serializable {
}
