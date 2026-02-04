package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.cache.CacheMetricsService;
import com.advansys.legal_ai_assistant.cache.RedisCacheService;
import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/cache")
public class CacheAdminController {

    private static final Logger log = LoggerFactory.getLogger(CacheAdminController.class);

    private final RedisCacheService cacheService;
    private final CacheMetricsService cacheMetricsService;

    public CacheAdminController(RedisCacheService cacheService, CacheMetricsService cacheMetricsService) {
        this.cacheService = cacheService;
        this.cacheMetricsService = cacheMetricsService;
    }

    @PostMapping("/invalidate/{namespace}")
    public ResponseEntity<Void> invalidateNamespace(@PathVariable String namespace) {
        log.info("Invalidating cache namespace {}", namespace);
        cacheService.clearNamespace(namespace);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/stats")
    public ResponseEntity<CacheStatistics> getCacheStatistics() {
        return ResponseEntity.ok(cacheMetricsService.getStatistics());
    }
}
