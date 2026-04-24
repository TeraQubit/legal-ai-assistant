package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.Embedding;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessionDocumentIngestionServiceTest {

    @Mock
    private SessionDocumentStore documentStore;

    @Mock
    private SessionDocumentStorageService storageService;

    @Mock
    private HybridOCRService hybridOCRService;

    @Mock
    private ChunkingService chunkingService;

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private LanguageDetectionService languageDetectionService;

    @Mock
    private DocumentClassificationService documentClassificationService;

    private SessionDocumentIngestionService ingestionService;

    @BeforeEach
    void setUp() {
        ingestionService = new SessionDocumentIngestionService(
            documentStore,
            storageService,
            hybridOCRService,
            chunkingService,
            embeddingModel,
            languageDetectionService,
            documentClassificationService,
            5,  // maxDocsPerSession
            26214400  // maxFileSize (25MB)
        );
    }

    @Test
    void ingestDocument_shouldProcessPdfSuccessfully() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("contract.pdf", "application/pdf", "PDF content");

        when(storageService.storeFile(eq(sessionId), any())).thenReturn("uuid_contract.pdf");
        when(storageService.loadFile(eq(sessionId), anyString())).thenReturn(null); // Not needed for this test

        when(hybridOCRService.extractText(any(), eq("application/pdf")))
            .thenReturn(new HybridOCRService.ExtractionResult(
                true, "Extracted contract text content", "tika", 1, null));

        Document chunk1 = new Document("Chunk 1 text");
        Document chunk2 = new Document("Chunk 2 text");
        when(chunkingService.chunkDocuments(anyList(), anyMap()))
            .thenReturn(List.of(chunk1, chunk2));

        // Mock embedding generation
        float[] embedding1 = new float[]{0.1f, 0.2f, 0.3f};
        float[] embedding2 = new float[]{0.4f, 0.5f, 0.6f};
        when(embeddingModel.embed(eq("Chunk 1 text"))).thenReturn(embedding1);
        when(embeddingModel.embed(eq("Chunk 2 text"))).thenReturn(embedding2);

        // Act
        SessionDocument result = ingestionService.ingestDocument(sessionId, file);

        // Assert
        assertNotNull(result);
        assertEquals(sessionId, result.getSessionId());
        assertEquals("contract.pdf", result.getOriginalFileName());
        assertEquals(ProcessingStatus.COMPLETED, result.getStatus());
        assertEquals(2, result.getChunkCount());

        // Verify store interactions
        verify(documentStore).addDocument(eq(sessionId), isNull(), any(SessionDocument.class));
        verify(documentStore, times(2)).addChunk(eq(sessionId), isNull(), any(SessionDocumentChunk.class));
    }

    @Test
    void ingestDocument_shouldRejectUnsupportedFileType() {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("script.exe", "application/octet-stream", "binary");

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () ->
            ingestionService.ingestDocument(sessionId, file)
        );

        verify(documentStore, never()).addDocument(anyString(), any(), any(SessionDocument.class));
    }

    @Test
    void ingestDocument_shouldRejectFileTooLarge() {
        // Arrange
        String sessionId = "session-123";
        byte[] largeContent = new byte[30 * 1024 * 1024]; // 30MB
        MultipartFile file = new MockMultipartFile(
            "file", "large.pdf", "application/pdf", largeContent);

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () ->
            ingestionService.ingestDocument(sessionId, file)
        );
    }

    @Test
    void ingestDocument_shouldRejectWhenMaxDocsExceeded() {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("doc.pdf", "application/pdf", "content");

        when(documentStore.getDocumentCount(sessionId, null)).thenReturn(5); // Already at max

        // Act & Assert
        assertThrows(IllegalStateException.class, () ->
            ingestionService.ingestDocument(sessionId, file)
        );
    }

    @Test
    void ingestDocument_shouldHandleExtractionFailure() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("corrupted.pdf", "application/pdf", "corrupted");

        when(storageService.storeFile(eq(sessionId), any())).thenReturn("uuid_corrupted.pdf");
        when(hybridOCRService.extractText(any(), anyString()))
            .thenReturn(new HybridOCRService.ExtractionResult(
                false, null, null, 0, "Failed to extract text"));

        // Act
        SessionDocument result = ingestionService.ingestDocument(sessionId, file);

        // Assert
        assertNotNull(result);
        assertEquals(ProcessingStatus.FAILED, result.getStatus());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getErrorMessage().contains("Failed to extract text"));

        verify(documentStore).addDocument(eq(sessionId), isNull(), any(SessionDocument.class));
        verify(documentStore, never()).addChunk(anyString(), any(), any(SessionDocumentChunk.class));
    }

    @Test
    void ingestDocument_shouldProcessDocxSuccessfully() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("document.docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX content");

        when(storageService.storeFile(eq(sessionId), any())).thenReturn("uuid_document.docx");
        when(hybridOCRService.extractText(any(), anyString()))
            .thenReturn(new HybridOCRService.ExtractionResult(
                true, "Word document content", "tika", 1, null));

        Document chunk = new Document("Word document content");
        when(chunkingService.chunkDocuments(anyList(), anyMap()))
            .thenReturn(List.of(chunk));

        float[] embedding = new float[]{0.1f, 0.2f, 0.3f};
        when(embeddingModel.embed(anyString())).thenReturn(embedding);

        // Act
        SessionDocument result = ingestionService.ingestDocument(sessionId, file);

        // Assert
        assertEquals(ProcessingStatus.COMPLETED, result.getStatus());
        assertEquals(1, result.getChunkCount());
    }

    @Test
    void ingestDocument_shouldProcessTxtSuccessfully() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MultipartFile file = createMockFile("notes.txt", "text/plain", "Plain text content");

        when(storageService.storeFile(eq(sessionId), any())).thenReturn("uuid_notes.txt");
        when(hybridOCRService.extractText(any(), eq("text/plain")))
            .thenReturn(new HybridOCRService.ExtractionResult(
                true, "Plain text content", "tika", 1, null));

        Document chunk = new Document("Plain text content");
        when(chunkingService.chunkDocuments(anyList(), anyMap()))
            .thenReturn(List.of(chunk));

        float[] embedding = new float[]{0.1f, 0.2f};
        when(embeddingModel.embed(anyString())).thenReturn(embedding);

        // Act
        SessionDocument result = ingestionService.ingestDocument(sessionId, file);

        // Assert
        assertEquals(ProcessingStatus.COMPLETED, result.getStatus());
    }

    @Test
    void deleteDocument_shouldRemoveDocumentAndChunks() throws IOException {
        // Arrange
        String sessionId = "session-123";
        String documentId = "doc-456";

        SessionDocument doc = new SessionDocument(sessionId, "test.pdf", "application/pdf", 1024);
        doc.setId(documentId);
        doc.setStoredFileName("uuid_test.pdf");

        when(documentStore.getDocument(sessionId, null, documentId)).thenReturn(doc);

        // Act
        ingestionService.deleteDocument(sessionId, documentId);

        // Assert
        verify(storageService).deleteFile(sessionId, "uuid_test.pdf");
        verify(documentStore).removeDocument(sessionId, null, documentId);
    }

    @Test
    void deleteDocument_shouldHandleNonExistentDocument() {
        // Arrange
        String sessionId = "session-123";
        String documentId = "non-existent";

        when(documentStore.getDocument(sessionId, null, documentId)).thenReturn(null);

        // Act & Assert - should not throw
        assertDoesNotThrow(() ->
            ingestionService.deleteDocument(sessionId, documentId)
        );
    }

    @Test
    void getSessionDocuments_shouldReturnAllDocuments() {
        // Arrange
        String sessionId = "session-123";
        SessionDocument doc1 = new SessionDocument(sessionId, "doc1.pdf", "application/pdf", 1024);
        SessionDocument doc2 = new SessionDocument(sessionId, "doc2.pdf", "application/pdf", 2048);

        when(documentStore.getDocuments(sessionId, null)).thenReturn(List.of(doc1, doc2));

        // Act
        List<SessionDocument> result = ingestionService.getSessionDocuments(sessionId);

        // Assert
        assertEquals(2, result.size());
    }

    @Test
    void clearSessionDocuments_shouldRemoveAllDocumentsAndFiles() throws IOException {
        // Arrange
        String sessionId = "session-123";

        // Act
        ingestionService.clearSessionDocuments(sessionId);

        // Assert
        verify(storageService).deleteSessionFiles(sessionId);
        verify(documentStore).removeSession(sessionId);
    }

    @Test
    void isSupportedFileType_shouldAcceptSupportedTypes() {
        assertTrue(ingestionService.isSupportedFileType("application/pdf"));
        assertTrue(ingestionService.isSupportedFileType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        assertTrue(ingestionService.isSupportedFileType("application/msword"));
        assertTrue(ingestionService.isSupportedFileType("text/plain"));
    }

    @Test
    void isSupportedFileType_shouldRejectUnsupportedTypes() {
        assertFalse(ingestionService.isSupportedFileType("application/octet-stream"));
        assertFalse(ingestionService.isSupportedFileType("image/png"));
        assertFalse(ingestionService.isSupportedFileType("application/zip"));
    }

    private MultipartFile createMockFile(String filename, String contentType, String content) {
        return new MockMultipartFile("file", filename, contentType, content.getBytes());
    }
}
