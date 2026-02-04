package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.cache.CacheMetricsService;
import com.advansys.legal_ai_assistant.cache.RedisCacheService;
import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CacheAdminControllerTest {

    @Mock
    private RedisCacheService cacheService;

    @Mock
    private CacheMetricsService cacheMetricsService;

    @InjectMocks
    private CacheAdminController controller;

    @Test
    void getCacheStatistics_shouldReturnStats() {
        CacheStatistics stats = new CacheStatistics(3, 1, 2, 0.75, 0.25);
        when(cacheMetricsService.getStatistics()).thenReturn(stats);

        ResponseEntity<CacheStatistics> response = controller.getCacheStatistics();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().hits()).isEqualTo(3);
        assertThat(response.getBody().misses()).isEqualTo(1);
        assertThat(response.getBody().puts()).isEqualTo(2);
    }

    @Test
    void invalidateNamespace_shouldClearCache() {
        ResponseEntity<Void> response = controller.invalidateNamespace("chat");

        assertThat(response.getStatusCode().value()).isEqualTo(202);
        verify(cacheService).clearNamespace(eq("chat"));
    }
}
