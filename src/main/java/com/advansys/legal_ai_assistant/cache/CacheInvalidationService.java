package com.advansys.legal_ai_assistant.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CacheInvalidationService {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationService.class);

    private final RedisCacheService cacheService;

    public CacheInvalidationService(RedisCacheService cacheService) {
        this.cacheService = cacheService;
    }

    public void invalidateDocumentCaches(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return;
        }
        cacheService.evictByPattern(CacheNames.ANALYSIS, documentId + ":*");
        cacheService.evictByPattern(CacheNames.EMBEDDING, documentId + ":*");
        cacheService.evictByPattern(CacheNames.DOCUMENT, documentId + ":*");
        invalidateSummaryCaches(documentId);
        invalidateRiskCaches(documentId);
        log.debug("Invalidated caches for document {}", documentId);
    }

    public void invalidateSummaryCaches(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return;
        }
        cacheService.evictByPattern(CacheNames.ANALYSIS, "summary:" + documentId + ":*");
        log.debug("Invalidated summary caches for document {}", documentId);
    }

    public void invalidateRiskCaches(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return;
        }
        cacheService.evictByPattern(CacheNames.ANALYSIS, "risks:" + documentId + ":*");
        log.debug("Invalidated risk caches for document {}", documentId);
    }
}
