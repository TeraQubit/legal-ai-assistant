package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory storage for session-scoped documents and their chunks.
 * Thread-safe implementation using ConcurrentHashMap.
 */
@Service
public class SessionDocumentStore {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentStore.class);

    private final ConcurrentHashMap<String, List<SessionDocument>> sessionDocuments = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<SessionDocumentChunk>> sessionChunks = new ConcurrentHashMap<>();

    /**
     * Adds a document to a session's document list.
     */
    public void addDocument(String sessionId, SessionDocument document) {
        sessionDocuments.compute(sessionId, (key, documents) -> {
            if (documents == null) {
                documents = Collections.synchronizedList(new ArrayList<>());
            }
            documents.add(document);
            log.debug("Added document '{}' to session '{}'", document.getOriginalFileName(), sessionId);
            return documents;
        });
    }

    /**
     * Gets all documents for a session.
     */
    public List<SessionDocument> getDocuments(String sessionId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(documents);
    }

    /**
     * Gets a specific document by ID within a session.
     */
    public SessionDocument getDocument(String sessionId, String documentId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents == null) {
            return null;
        }
        return documents.stream()
            .filter(doc -> doc.getId().equals(documentId))
            .findFirst()
            .orElse(null);
    }

    /**
     * Adds a chunk to a session's chunk list.
     */
    public void addChunk(String sessionId, SessionDocumentChunk chunk) {
        sessionChunks.compute(sessionId, (key, chunks) -> {
            if (chunks == null) {
                chunks = Collections.synchronizedList(new ArrayList<>());
            }
            chunks.add(chunk);
            return chunks;
        });
    }

    /**
     * Adds multiple chunks to a session.
     */
    public void addChunks(String sessionId, List<SessionDocumentChunk> chunks) {
        for (SessionDocumentChunk chunk : chunks) {
            addChunk(sessionId, chunk);
        }
        log.debug("Added {} chunks to session '{}'", chunks.size(), sessionId);
    }

    /**
     * Gets all chunks for a session.
     */
    public List<SessionDocumentChunk> getChunks(String sessionId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(chunks);
    }

    /**
     * Gets chunks for a specific document within a session.
     */
    public List<SessionDocumentChunk> getChunksForDocument(String sessionId, String documentId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks == null) {
            return Collections.emptyList();
        }
        return chunks.stream()
            .filter(chunk -> chunk.getDocumentId().equals(documentId))
            .collect(Collectors.toList());
    }

    /**
     * Removes all documents and chunks for a session.
     */
    public void removeSession(String sessionId) {
        sessionDocuments.remove(sessionId);
        sessionChunks.remove(sessionId);
        log.info("Removed all documents and chunks for session '{}'", sessionId);
    }

    /**
     * Removes a specific document and its chunks from a session.
     */
    public void removeDocument(String sessionId, String documentId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents != null) {
            documents.removeIf(doc -> doc.getId().equals(documentId));
        }

        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks != null) {
            chunks.removeIf(chunk -> chunk.getDocumentId().equals(documentId));
        }

        log.debug("Removed document '{}' and its chunks from session '{}'", documentId, sessionId);
    }

    /**
     * Gets all session IDs that have documents.
     */
    public Set<String> getAllSessionIds() {
        Set<String> allIds = new HashSet<>();
        allIds.addAll(sessionDocuments.keySet());
        allIds.addAll(sessionChunks.keySet());
        return allIds;
    }

    /**
     * Checks if a session has any documents.
     */
    public boolean hasDocuments(String sessionId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        return documents != null && !documents.isEmpty();
    }

    /**
     * Gets the document count for a session.
     */
    public int getDocumentCount(String sessionId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        return documents == null ? 0 : documents.size();
    }

    /**
     * Gets the chunk count for a session.
     */
    public int getChunkCount(String sessionId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        return chunks == null ? 0 : chunks.size();
    }

    /**
     * Updates a document in the store.
     */
    public void updateDocument(String sessionId, SessionDocument document) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents != null) {
            for (int i = 0; i < documents.size(); i++) {
                if (documents.get(i).getId().equals(document.getId())) {
                    documents.set(i, document);
                    log.debug("Updated document '{}' in session '{}'", document.getId(), sessionId);
                    return;
                }
            }
        }
    }
}
