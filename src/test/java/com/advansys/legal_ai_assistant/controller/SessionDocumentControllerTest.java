package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.SessionDocumentInfo;
import com.advansys.legal_ai_assistant.dto.SessionDocumentUploadResponse;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentIngestionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SessionDocumentController.class)
class SessionDocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SessionDocumentIngestionService ingestionService;

    @Test
    void uploadDocument_shouldReturnSuccessResponse() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "contract.pdf", "application/pdf", "PDF content".getBytes());

        SessionDocument document = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 11);
        document.markAsCompleted();
        document.addChunk(null); // Simulate chunk
        document.addChunk(null);

        when(ingestionService.ingestDocument(eq(sessionId), any())).thenReturn(document);

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fileName").value("contract.pdf"))
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.chunkCount").value(2))
            .andExpect(jsonPath("$.message").value("Document processed successfully"));
    }

    @Test
    void uploadDocument_shouldReturnBadRequestForMissingFile() throws Exception {
        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .param("sessionId", "session-123"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void uploadDocument_shouldReturnBadRequestForMissingSessionId() throws Exception {
        // Arrange
        MockMultipartFile file = new MockMultipartFile(
            "file", "contract.pdf", "application/pdf", "PDF content".getBytes());

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file))
            .andExpect(status().isBadRequest());
    }

    @Test
    void uploadDocument_shouldHandleUnsupportedFileType() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "script.exe", "application/octet-stream", "binary".getBytes());

        when(ingestionService.ingestDocument(eq(sessionId), any()))
            .thenThrow(new IllegalArgumentException("Unsupported file type"));

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Unsupported file type"));
    }

    @Test
    void uploadDocument_shouldHandleProcessingFailure() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "corrupted.pdf", "application/pdf", "corrupted".getBytes());

        SessionDocument document = new SessionDocument(sessionId, "corrupted.pdf", "application/pdf", 9);
        document.markAsFailed("Failed to extract text");

        when(ingestionService.ingestDocument(eq(sessionId), any())).thenReturn(document);

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FAILED"))
            .andExpect(jsonPath("$.chunkCount").value(0));
    }

    @Test
    void uploadDocument_shouldHandleMaxDocsExceeded() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "doc.pdf", "application/pdf", "content".getBytes());

        when(ingestionService.ingestDocument(eq(sessionId), any()))
            .thenThrow(new IllegalStateException("Maximum documents per session reached"));

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Maximum documents per session reached"));
    }

    @Test
    void getSessionDocuments_shouldReturnDocumentList() throws Exception {
        // Arrange
        String sessionId = "session-123";
        SessionDocument doc1 = new SessionDocument(sessionId, "doc1.pdf", "application/pdf", 1024);
        SessionDocument doc2 = new SessionDocument(sessionId, "doc2.pdf", "application/pdf", 2048);
        doc1.markAsCompleted();
        doc2.markAsCompleted();

        when(ingestionService.getSessionDocuments(sessionId)).thenReturn(List.of(doc1, doc2));

        // Act & Assert
        mockMvc.perform(get("/api/session/documents/{sessionId}", sessionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].fileName").value("doc1.pdf"))
            .andExpect(jsonPath("$[1].fileName").value("doc2.pdf"));
    }

    @Test
    void getSessionDocuments_shouldReturnEmptyListForNewSession() throws Exception {
        // Arrange
        String sessionId = "new-session";
        when(ingestionService.getSessionDocuments(sessionId)).thenReturn(List.of());

        // Act & Assert
        mockMvc.perform(get("/api/session/documents/{sessionId}", sessionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deleteDocument_shouldReturnNoContent() throws Exception {
        // Arrange
        String sessionId = "session-123";
        String documentId = "doc-456";

        doNothing().when(ingestionService).deleteDocument(sessionId, documentId);

        // Act & Assert
        mockMvc.perform(delete("/api/session/documents/{sessionId}/{documentId}", sessionId, documentId))
            .andExpect(status().isNoContent());

        verify(ingestionService).deleteDocument(sessionId, documentId);
    }

    @Test
    void deleteDocument_shouldHandleNotFound() throws Exception {
        // Arrange
        String sessionId = "session-123";
        String documentId = "non-existent";

        doNothing().when(ingestionService).deleteDocument(sessionId, documentId);

        // Act & Assert - should still return 204 even if document doesn't exist
        mockMvc.perform(delete("/api/session/documents/{sessionId}/{documentId}", sessionId, documentId))
            .andExpect(status().isNoContent());
    }

    @Test
    void clearSessionDocuments_shouldReturnNoContent() throws Exception {
        // Arrange
        String sessionId = "session-123";

        doNothing().when(ingestionService).clearSessionDocuments(sessionId);

        // Act & Assert
        mockMvc.perform(delete("/api/session/documents/{sessionId}", sessionId))
            .andExpect(status().isNoContent());

        verify(ingestionService).clearSessionDocuments(sessionId);
    }

    @Test
    void uploadDocument_shouldHandleInternalError() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "doc.pdf", "application/pdf", "content".getBytes());

        when(ingestionService.ingestDocument(eq(sessionId), any()))
            .thenThrow(new RuntimeException("Internal error"));

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("Internal error"));
    }
}
