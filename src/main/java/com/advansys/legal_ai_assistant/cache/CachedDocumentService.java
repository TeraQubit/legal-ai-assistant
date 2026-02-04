package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.DocumentMetadataCacheEntry;
import com.advansys.legal_ai_assistant.cache.model.EmbeddingCacheEntry;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CachedDocumentService {

    private static final Logger log = LoggerFactory.getLogger(CachedDocumentService.class);
    private static final Duration EMBEDDING_TTL = Duration.ofDays(30);
    private static final Duration METADATA_TTL = Duration.ofDays(7);

    private final SessionDocumentStore documentStore;
    private final RedisCacheService cacheService;

    public CachedDocumentService(SessionDocumentStore documentStore, RedisCacheService cacheService) {
        this.documentStore = documentStore;
        this.cacheService = cacheService;
    }

    public List<SessionDocumentChunk> getChunks(String sessionId, String userId) {
        return documentStore.getChunks(sessionId, userId);
    }

    public List<SessionDocument> getDocuments(String sessionId, String userId) {
        List<SessionDocument> documents = documentStore.getDocuments(sessionId, userId);
        documents.forEach(this::cacheMetadataIfMissing);
        return documents;
    }

    public float[] getEmbedding(SessionDocumentChunk chunk) {
        if (chunk == null) {
            return null;
        }
        String key = chunk.getDocumentId() + ":" + chunk.getChunkIndex();
        Optional<EmbeddingCacheEntry> cached = cacheService.get(CacheNames.EMBEDDING, key, EmbeddingCacheEntry.class);
        if (cached.isPresent()) {
            return cached.get().embedding();
        }
        float[] embedding = chunk.getEmbedding();
        if (embedding == null) {
            return null;
        }
        EmbeddingCacheEntry entry = new EmbeddingCacheEntry(
            chunk.getDocumentId(),
            chunk.getChunkIndex(),
            chunk.getText(),
            embedding,
            "default",
            Instant.now()
        );
        cacheService.put(CacheNames.EMBEDDING, key, entry, EMBEDDING_TTL);
        return embedding;
    }

    public DocumentMetadataCacheEntry cacheMetadataIfMissing(SessionDocument document) {
        if (document == null) {
            return null;
        }
        String key = document.getId() + ":metadata";
        Optional<DocumentMetadataCacheEntry> cached = cacheService.get(CacheNames.DOCUMENT, key, DocumentMetadataCacheEntry.class);
        if (cached.isPresent()) {
            return cached.get();
        }
        DocumentMetadataCacheEntry entry = new DocumentMetadataCacheEntry(
            document.getId(),
            document.getOriginalFileName(),
            document.getContentType(),
            document.getFileSize(),
            null,
            document.getUploadedAt() == null ? null : document.getUploadedAt().atZone(ZoneId.systemDefault()).toInstant(),
            document.getUserId(),
            document.getSessionId(),
            document.getExtractedText() == null ? null : document.getExtractedText().length(),
            document.getChunkCount()
        );
        cacheService.put(CacheNames.DOCUMENT, key, entry, METADATA_TTL);
        log.debug("Cached metadata for document {}", document.getId());
        return entry;
    }
}
