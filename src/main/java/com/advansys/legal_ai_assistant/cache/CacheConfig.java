package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;

public record CacheConfig(String prefix, String environment, Duration defaultTtl) {
}
