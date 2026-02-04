package com.advansys.legal_ai_assistant.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Represents a chunk of a session document with its embedding vector.
 * Used for in-memory vector similarity search.
 */
public class SessionDocumentChunk implements Serializable {

    private String id;
    private String documentId;
    private String sessionId;
    private String userId;
    private int chunkIndex;
    private String text;
    private float[] embedding;
    private Map<String, Object> metadata;

    public SessionDocumentChunk() {
        this.id = UUID.randomUUID().toString();
        this.metadata = new HashMap<>();
    }

    public SessionDocumentChunk(String documentId, String sessionId, int chunkIndex, String text) {
        this();
        this.documentId = documentId;
        this.sessionId = sessionId;
        this.chunkIndex = chunkIndex;
        this.text = text;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDocumentId() {
        return documentId;
    }

    public void setDocumentId(String documentId) {
        this.documentId = documentId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    public void setChunkIndex(int chunkIndex) {
        this.chunkIndex = chunkIndex;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public void addMetadata(String key, Object value) {
        this.metadata.put(key, value);
    }

    public boolean hasEmbedding() {
        return embedding != null && embedding.length > 0;
    }
}
