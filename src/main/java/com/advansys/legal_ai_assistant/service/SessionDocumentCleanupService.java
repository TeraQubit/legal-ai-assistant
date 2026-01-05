package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Service for cleaning up session documents.
 * Handles both on-demand cleanup and scheduled cleanup of orphaned sessions.
 */
@Service
public class SessionDocumentCleanupService {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentCleanupService.class);

    private final SessionDocumentStore documentStore;
    private final SessionDocumentStorageService storageService;
    private final long cleanupIntervalMs;

    public SessionDocumentCleanupService(
            SessionDocumentStore documentStore,
            SessionDocumentStorageService storageService,
            @Value("${legal.session-documents.cleanup-interval:1800000}") long cleanupIntervalMs) {
        this.documentStore = documentStore;
        this.storageService = storageService;
        this.cleanupIntervalMs = cleanupIntervalMs;
    }

    /**
     * Cleans up all documents and files for a specific session.
     * Called when a session is destroyed or user clears chat.
     */
    public void cleanupSession(String sessionId) {
        log.info("Cleaning up session documents for session '{}'", sessionId);

        try {
            // Delete files from disk
            storageService.deleteSessionFiles(sessionId);

            // Remove from memory store
            documentStore.removeSession(sessionId);

            log.info("Successfully cleaned up session '{}'", sessionId);
        } catch (IOException e) {
            log.error("Failed to cleanup session '{}': {}", sessionId, e.getMessage(), e);
        }
    }

    /**
     * Scheduled task to clean up orphaned sessions.
     * Runs at fixed intervals defined by cleanupIntervalMs property.
     */
    @Scheduled(fixedRateString = "${legal.session-documents.cleanup-interval:1800000}")
    public void cleanupOrphanedSessions() {
        log.debug("Running scheduled session cleanup");

        Set<String> sessionIds = documentStore.getAllSessionIds();

        if (sessionIds.isEmpty()) {
            log.debug("No sessions to cleanup");
            return;
        }

        int cleanedCount = 0;
        for (String sessionId : sessionIds) {
            // Check if session has any recent activity
            // For now, we'll check if any documents are older than 2 hours
            if (isSessionOrphaned(sessionId)) {
                log.info("Cleaning up orphaned session: {}", sessionId);
                cleanupSession(sessionId);
                cleanedCount++;
            }
        }

        if (cleanedCount > 0) {
            log.info("Cleaned up {} orphaned sessions", cleanedCount);
        }
    }

    /**
     * Checks if a session appears to be orphaned (no recent activity).
     * A session is considered orphaned if all documents are older than 2 hours.
     */
    private boolean isSessionOrphaned(String sessionId) {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(2);

        return documentStore.getDocuments(sessionId).stream()
            .allMatch(doc -> doc.getUploadedAt() != null && doc.getUploadedAt().isBefore(cutoff));
    }

    /**
     * Gets statistics about current session storage.
     */
    public SessionStorageStats getStorageStats() {
        Set<String> sessionIds = documentStore.getAllSessionIds();
        int totalDocuments = 0;
        int totalChunks = 0;

        for (String sessionId : sessionIds) {
            totalDocuments += documentStore.getDocumentCount(sessionId);
            totalChunks += documentStore.getChunkCount(sessionId);
        }

        return new SessionStorageStats(sessionIds.size(), totalDocuments, totalChunks);
    }

    /**
     * Record for session storage statistics.
     */
    public record SessionStorageStats(
        int activeSessions,
        int totalDocuments,
        int totalChunks
    ) {}
}
