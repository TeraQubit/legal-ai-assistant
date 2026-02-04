package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

@Service
public class RedisDistributedLockService implements DistributedLockService {

    private static final Logger log = LoggerFactory.getLogger(RedisDistributedLockService.class);

    private static final RedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
        "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
        Long.class
    );

    private final RedisTemplate<String, Object> redisTemplate;

    public RedisDistributedLockService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Optional<String> tryLock(String lockKey, Duration ttl) {
        String lockId = UUID.randomUUID().toString();
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(lockKey, lockId, ttl);
            return Boolean.TRUE.equals(acquired) ? Optional.of(lockId) : Optional.empty();
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable while acquiring lock {}", lockKey, ex);
            return Optional.empty();
        }
    }

    @Override
    public boolean unlock(String lockKey, String lockId) {
        try {
            Long result = redisTemplate.execute(UNLOCK_SCRIPT, List.of(lockKey), lockId);
            return result != null && result > 0;
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable while releasing lock {}", lockKey, ex);
            return false;
        }
    }

    @Override
    public <T> Optional<T> executeWithLock(String lockKey, Duration ttl, Supplier<T> supplier) {
        Optional<String> lockId = tryLock(lockKey, ttl);
        if (lockId.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(supplier.get());
        } finally {
            unlock(lockKey, lockId.get());
        }
    }
}
