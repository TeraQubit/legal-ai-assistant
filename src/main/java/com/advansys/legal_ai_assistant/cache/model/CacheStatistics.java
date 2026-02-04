package com.advansys.legal_ai_assistant.cache.model;

import java.io.Serializable;

public record CacheStatistics(
    long hits,
    long misses,
    long puts,
    double hitRate,
    double missRate
) implements Serializable {
}
