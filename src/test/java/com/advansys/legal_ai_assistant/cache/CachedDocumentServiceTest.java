package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.DocumentMetadataCacheEntry;
import com.advansys.legal_ai_assistant.cache.model.EmbeddingCacheEntry;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CachedDocumentServiceTest {

    @Mock
    private SessionDocumentStore documentStore;

    @Mock
    private RedisCacheService cacheService;

    @Test
    void getEmbedding_shouldCacheWhenMissing() {
        SessionDocumentChunk chunk = new SessionDocumentChunk("doc-1", "session", 0, "text");
        chunk.setEmbedding(new float[] {1.0f, 2.0f});

        when(cacheService.get(eq(CacheNames.EMBEDDING), anyString(), eq(EmbeddingCacheEntry.class)))
            .thenReturn(Optional.empty());

        CachedDocumentService service = new CachedDocumentService(documentStore, cacheService);

        float[] embedding = service.getEmbedding(chunk);

        assertThat(embedding).isNotNull();
        verify(cacheService).put(eq(CacheNames.EMBEDDING), anyString(), any(EmbeddingCacheEntry.class), any());
    }

    @Test
    void cacheMetadataIfMissing_shouldSkipWhenCached() {
        SessionDocument document = new SessionDocument("session", "file.pdf", "application/pdf", 100L);
        document.setExtractedText("content");
        document.setUploadedAt(java.time.LocalDateTime.now());

        DocumentMetadataCacheEntry cached = new DocumentMetadataCacheEntry(
            document.getId(),
            document.getOriginalFileName(),
            document.getContentType(),
            document.getFileSize(),
            null,
            Instant.now(),
            document.getUserId(),
            document.getSessionId(),
            7,
            0
        );

        when(cacheService.get(eq(CacheNames.DOCUMENT), anyString(), eq(DocumentMetadataCacheEntry.class)))
            .thenReturn(Optional.of(cached));

        CachedDocumentService service = new CachedDocumentService(documentStore, cacheService);
        DocumentMetadataCacheEntry result = service.cacheMetadataIfMissing(document);

        assertThat(result).isEqualTo(cached);
        verify(cacheService, never()).put(eq(CacheNames.DOCUMENT), anyString(), any(), any());
    }

    @Test
    void cacheMetadataIfMissing_shouldCacheWhenAbsent() {
        SessionDocument document = new SessionDocument("session", "file.pdf", "application/pdf", 100L);
        document.setExtractedText("content");
        document.setUploadedAt(java.time.LocalDateTime.now());

        when(cacheService.get(eq(CacheNames.DOCUMENT), anyString(), eq(DocumentMetadataCacheEntry.class)))
            .thenReturn(Optional.empty());

        CachedDocumentService service = new CachedDocumentService(documentStore, cacheService);
        DocumentMetadataCacheEntry result = service.cacheMetadataIfMissing(document);

        assertThat(result).isNotNull();
        ArgumentCaptor<DocumentMetadataCacheEntry> captor = ArgumentCaptor.forClass(DocumentMetadataCacheEntry.class);
        verify(cacheService).put(eq(CacheNames.DOCUMENT), anyString(), captor.capture(), any());
        assertThat(captor.getValue().documentId()).isEqualTo(document.getId());
    }
}
