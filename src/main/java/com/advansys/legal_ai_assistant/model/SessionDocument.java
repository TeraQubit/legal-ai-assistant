package com.advansys.legal_ai_assistant.model;

import com.advansys.legal_ai_assistant.dto.DocumentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a session-scoped document that is temporarily stored in memory.
 * Unlike LegalDocument, this is not persisted to the database.
 */
public class SessionDocument implements Serializable {

    private String id;
    private String sessionId;
    private String userId;
    private String originalFileName;
    private String contentType;
    private long fileSize;
    private String extractedText;
    private List<SessionDocumentChunk> chunks;
    private ProcessingStatus status;
    private LocalDateTime uploadedAt;
    private LocalDateTime processedAt;
    private String errorMessage;
    private String storedFileName;
    private String markdownFileName;

    // Bilingual analysis fields
    private LanguageCode detectedLanguage;
    private DocumentType detectedType;
    private DocumentType userOverrideType;
    private Double classificationConfidence;
    private Double ocrConfidence;

    public SessionDocument() {
        this.id = UUID.randomUUID().toString();
        this.chunks = new ArrayList<>();
        this.status = ProcessingStatus.PENDING;
        this.uploadedAt = LocalDateTime.now();
    }

    public SessionDocument(String sessionId, String originalFileName, String contentType, long fileSize) {
        this();
        this.sessionId = sessionId;
        this.originalFileName = originalFileName;
        this.contentType = contentType;
        this.fileSize = fileSize;
    }

    public SessionDocument(String sessionId, String userId, String originalFileName, String contentType, long fileSize) {
        this(sessionId, originalFileName, contentType, fileSize);
        this.userId = userId;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getOriginalFileName() {
        return originalFileName;
    }

    public void setOriginalFileName(String originalFileName) {
        this.originalFileName = originalFileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public void setExtractedText(String extractedText) {
        this.extractedText = extractedText;
    }

    public List<SessionDocumentChunk> getChunks() {
        return chunks;
    }

    public void setChunks(List<SessionDocumentChunk> chunks) {
        this.chunks = chunks;
    }

    public void addChunk(SessionDocumentChunk chunk) {
        this.chunks.add(chunk);
    }

    public ProcessingStatus getStatus() {
        return status;
    }

    public void setStatus(ProcessingStatus status) {
        this.status = status;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getStoredFileName() {
        return storedFileName;
    }

    public void setStoredFileName(String storedFileName) {
        this.storedFileName = storedFileName;
    }

    public String getMarkdownFileName() {
        return markdownFileName;
    }

    public void setMarkdownFileName(String markdownFileName) {
        this.markdownFileName = markdownFileName;
    }

    public boolean hasMarkdownFile() {
        return markdownFileName != null && !markdownFileName.isEmpty();
    }

    public int getChunkCount() {
        return chunks != null ? chunks.size() : 0;
    }

    public void markAsProcessing() {
        this.status = ProcessingStatus.PROCESSING;
    }

    public void markAsCompleted() {
        this.status = ProcessingStatus.COMPLETED;
        this.processedAt = LocalDateTime.now();
    }

    public void markAsFailed(String errorMessage) {
        this.status = ProcessingStatus.FAILED;
        this.errorMessage = errorMessage;
        this.processedAt = LocalDateTime.now();
    }

    // Bilingual analysis getters and setters

    public LanguageCode getDetectedLanguage() {
        return detectedLanguage;
    }

    public void setDetectedLanguage(LanguageCode detectedLanguage) {
        this.detectedLanguage = detectedLanguage;
    }

    public DocumentType getDetectedType() {
        return detectedType;
    }

    public void setDetectedType(DocumentType detectedType) {
        this.detectedType = detectedType;
    }

    public DocumentType getUserOverrideType() {
        return userOverrideType;
    }

    public void setUserOverrideType(DocumentType userOverrideType) {
        this.userOverrideType = userOverrideType;
    }

    public Double getClassificationConfidence() {
        return classificationConfidence;
    }

    public void setClassificationConfidence(Double classificationConfidence) {
        this.classificationConfidence = classificationConfidence;
    }

    public Double getOcrConfidence() {
        return ocrConfidence;
    }

    public void setOcrConfidence(Double ocrConfidence) {
        this.ocrConfidence = ocrConfidence;
    }

    public DocumentType effectiveType() {
        if (userOverrideType != null) {
            return userOverrideType;
        }
        return detectedType != null ? detectedType : DocumentType.OTHER;
    }
}
