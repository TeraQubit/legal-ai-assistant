package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

public interface DistributedLockService {

    Optional<String> tryLock(String lockKey, Duration ttl);

    boolean unlock(String lockKey, String lockId);

    <T> Optional<T> executeWithLock(String lockKey, Duration ttl, Supplier<T> supplier);
}
