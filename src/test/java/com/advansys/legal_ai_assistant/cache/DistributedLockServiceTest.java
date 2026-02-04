package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DistributedLockServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    private RedisDistributedLockService lockService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lockService = new RedisDistributedLockService(redisTemplate);
    }

    @Test
    void tryLock_shouldReturnLockIdWhenAcquired() {
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        Optional<String> lockId = lockService.tryLock("lock-key", Duration.ofSeconds(5));

        assertThat(lockId).isPresent();
    }

    @Test
    void unlock_shouldReturnTrueWhenReleased() {
        when(redisTemplate.execute(any(), any(), any())).thenReturn(1L);

        boolean released = lockService.unlock("lock-key", "lock-id");

        assertThat(released).isTrue();
        verify(redisTemplate).execute(any(), any(), any());
    }

    @Test
    void executeWithLock_shouldRunSupplierWhenLockAcquired() {
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(redisTemplate.execute(any(), any(), any())).thenReturn(1L);

        Optional<String> result = lockService.executeWithLock("lock-key", Duration.ofSeconds(5), () -> "value");

        assertThat(result).contains("value");
    }
}
