package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;
import java.util.Optional;

public interface RedisCacheService {

    <T> Optional<T> get(String namespace, String key, Class<T> type);

    void put(String namespace, String key, Object value);

    void put(String namespace, String key, Object value, Duration ttl);

    void evict(String namespace, String key);

    void evictByPattern(String namespace, String pattern);

    void clearNamespace(String namespace);
}
