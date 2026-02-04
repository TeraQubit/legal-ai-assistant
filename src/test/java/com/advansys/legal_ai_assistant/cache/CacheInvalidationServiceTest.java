package com.advansys.legal_ai_assistant.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CacheInvalidationServiceTest {

    @Mock
    private RedisCacheService cacheService;

    @Test
    void invalidateDocumentCaches_shouldEvictNamespaces() {
        CacheInvalidationService service = new CacheInvalidationService(cacheService);

        service.invalidateDocumentCaches("doc-1");

        verify(cacheService).evictByPattern(eq(CacheNames.ANALYSIS), eq("doc-1:*") );
        verify(cacheService).evictByPattern(eq(CacheNames.EMBEDDING), eq("doc-1:*"));
        verify(cacheService).evictByPattern(eq(CacheNames.DOCUMENT), eq("doc-1:*"));
    }
}
