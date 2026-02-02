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
        if (document != null && document.getUserId() == null) {
            log.debug("Adding document without userId for session '{}'", sessionId);
        }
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
     * Adds a document to a session for a specific user.
     */
    public void addDocument(String sessionId, String userId, SessionDocument document) {
        if (document != null && document.getUserId() == null) {
            document.setUserId(userId);
        }
        addDocument(sessionId, document);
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
     * Gets all documents for a session filtered by userId.
     */
    public List<SessionDocument> getDocuments(String sessionId, String userId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents == null) {
            return Collections.emptyList();
        }
        return documents.stream()
            .filter(doc -> matchesUser(doc.getUserId(), userId))
            .collect(Collectors.toList());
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
     * Gets a specific document by ID within a session for a specific user.
     */
    public SessionDocument getDocument(String sessionId, String userId, String documentId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents == null) {
            return null;
        }
        return documents.stream()
            .filter(doc -> matchesUser(doc.getUserId(), userId))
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
     * Adds a chunk to a session for a specific user.
     */
    public void addChunk(String sessionId, String userId, SessionDocumentChunk chunk) {
        if (chunk != null && chunk.getUserId() == null) {
            chunk.setUserId(userId);
        }
        addChunk(sessionId, chunk);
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
     * Gets all chunks for a session filtered by userId.
     */
    public List<SessionDocumentChunk> getChunks(String sessionId, String userId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks == null) {
            return Collections.emptyList();
        }
        return chunks.stream()
            .filter(chunk -> matchesUser(chunk.getUserId(), userId))
            .collect(Collectors.toList());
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
     * Gets chunks for a specific document within a session for a user.
     */
    public List<SessionDocumentChunk> getChunksForDocument(String sessionId, String userId, String documentId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks == null) {
            return Collections.emptyList();
        }
        return chunks.stream()
            .filter(chunk -> matchesUser(chunk.getUserId(), userId))
            .filter(chunk -> chunk.getDocumentId().equals(documentId))
            .collect(Collectors.toList());
    }

    /**
     * Removes all documents and chunks for a session.
     */
    public void removeSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            log.debug("Skipping session removal for empty session id");
            return;
        }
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
     * Removes a specific document and its chunks from a session for a user.
     */
    public void removeDocument(String sessionId, String userId, String documentId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents != null) {
            documents.removeIf(doc -> matchesUser(doc.getUserId(), userId) && doc.getId().equals(documentId));
        }

        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks != null) {
            chunks.removeIf(chunk -> matchesUser(chunk.getUserId(), userId) && chunk.getDocumentId().equals(documentId));
        }

        log.debug("Removed document '{}' and its chunks from session '{}' for user '{}'", documentId, sessionId, userId);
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
     * Checks if a session has any documents for a user.
     */
    public boolean hasDocuments(String sessionId, String userId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        return documents != null && documents.stream().anyMatch(doc -> matchesUser(doc.getUserId(), userId));
    }

    /**
     * Gets the document count for a session.
     */
    public int getDocumentCount(String sessionId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        return documents == null ? 0 : documents.size();
    }

    /**
     * Gets the document count for a session filtered by userId.
     */
    public int getDocumentCount(String sessionId, String userId) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents == null) {
            return 0;
        }
        return (int) documents.stream().filter(doc -> matchesUser(doc.getUserId(), userId)).count();
    }

    /**
     * Gets the chunk count for a session.
     */
    public int getChunkCount(String sessionId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        return chunks == null ? 0 : chunks.size();
    }

    /**
     * Gets the chunk count for a session filtered by userId.
     */
    public int getChunkCount(String sessionId, String userId) {
        List<SessionDocumentChunk> chunks = sessionChunks.get(sessionId);
        if (chunks == null) {
            return 0;
        }
        return (int) chunks.stream().filter(chunk -> matchesUser(chunk.getUserId(), userId)).count();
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

    /**
     * Updates a document in the store for a user.
     */
    public void updateDocument(String sessionId, String userId, SessionDocument document) {
        List<SessionDocument> documents = sessionDocuments.get(sessionId);
        if (documents != null) {
            for (int i = 0; i < documents.size(); i++) {
                SessionDocument existing = documents.get(i);
                if (existing.getId().equals(document.getId()) && matchesUser(existing.getUserId(), userId)) {
                    documents.set(i, document);
                    log.debug("Updated document '{}' in session '{}' for user '{}'", document.getId(), sessionId, userId);
                    return;
                }
            }
        }
    }

    private boolean matchesUser(String documentUserId, String userId) {
        return userId == null || Objects.equals(documentUserId, userId);
    }
}
