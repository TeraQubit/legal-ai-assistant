package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.SessionDocumentInfo;
import com.advansys.legal_ai_assistant.dto.SessionDocumentUploadResponse;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.metrics.QueryMetricsService;
import com.advansys.legal_ai_assistant.security.JwtAuthenticationFilter;
import com.advansys.legal_ai_assistant.service.BilingualRiskReportService;
import com.advansys.legal_ai_assistant.service.BilingualSummaryService;
import com.advansys.legal_ai_assistant.service.SessionDocumentIngestionService;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import com.advansys.legal_ai_assistant.cache.CacheInvalidationService;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SessionDocumentController.class)
@AutoConfigureMockMvc(addFilters = false)
class SessionDocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SessionDocumentIngestionService ingestionService;

    @MockBean
    private CacheInvalidationService cacheInvalidationService;

    @MockBean
    private AuthenticationHelper authenticationHelper;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private QueryMetricsService queryMetricsService;

    @MockBean
    private BilingualSummaryService summaryService;

    @MockBean
    private BilingualRiskReportService riskReportService;

    @MockBean
    private SessionDocumentStore documentStore;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(UUID.randomUUID());
        testUser.setUsername("admin");
        when(authenticationHelper.requireCurrentUser()).thenReturn(testUser);
    }

    @Test
    void uploadDocument_shouldReturnSuccessResponse() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "contract.pdf", "application/pdf", "PDF content".getBytes());

        SessionDocument document = new SessionDocument(sessionId, testUser.getId().toString(), "contract.pdf", "application/pdf", 11);
        document.markAsCompleted();
        document.addChunk(null); // Simulate chunk
        document.addChunk(null);

        when(ingestionService.ingestDocument(anyString(), anyString(), any(), any())).thenReturn(document);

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

        when(ingestionService.ingestDocument(anyString(), anyString(), any(), any()))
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

        SessionDocument document = new SessionDocument(sessionId, testUser.getId().toString(), "corrupted.pdf", "application/pdf", 9);
        document.markAsFailed("Failed to extract text");

        when(ingestionService.ingestDocument(anyString(), anyString(), any(), any())).thenReturn(document);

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

        when(ingestionService.ingestDocument(anyString(), anyString(), any(), any()))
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
        SessionDocument doc1 = new SessionDocument(sessionId, testUser.getId().toString(), "doc1.pdf", "application/pdf", 1024);
        SessionDocument doc2 = new SessionDocument(sessionId, testUser.getId().toString(), "doc2.pdf", "application/pdf", 2048);
        doc1.markAsCompleted();
        doc2.markAsCompleted();

        when(ingestionService.getSessionDocuments(anyString(), anyString())).thenReturn(List.of(doc1, doc2));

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
        when(ingestionService.getSessionDocuments(anyString(), anyString())).thenReturn(List.of());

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

        doNothing().when(ingestionService).deleteDocument(anyString(), anyString(), eq(documentId));

        // Act & Assert
        mockMvc.perform(delete("/api/session/documents/{sessionId}/{documentId}", sessionId, documentId))
            .andExpect(status().isNoContent());

        verify(ingestionService).deleteDocument(anyString(), anyString(), eq(documentId));
    }

    @Test
    void deleteDocument_shouldHandleNotFound() throws Exception {
        // Arrange
        String sessionId = "session-123";
        String documentId = "non-existent";

        doNothing().when(ingestionService).deleteDocument(anyString(), anyString(), eq(documentId));

        // Act & Assert - should still return 204 even if document doesn't exist
        mockMvc.perform(delete("/api/session/documents/{sessionId}/{documentId}", sessionId, documentId))
            .andExpect(status().isNoContent());
    }

    @Test
    void clearSessionDocuments_shouldReturnNoContent() throws Exception {
        // Arrange
        String sessionId = "session-123";

        doNothing().when(ingestionService).clearSessionDocuments(anyString(), anyString());

        // Act & Assert
        mockMvc.perform(delete("/api/session/documents/{sessionId}", sessionId))
            .andExpect(status().isNoContent());

        verify(ingestionService).clearSessionDocuments(anyString(), anyString());
    }

    @Test
    void uploadDocument_shouldHandleInternalError() throws Exception {
        // Arrange
        String sessionId = "session-123";
        MockMultipartFile file = new MockMultipartFile(
            "file", "doc.pdf", "application/pdf", "content".getBytes());

        when(ingestionService.ingestDocument(anyString(), anyString(), any(), any()))
            .thenThrow(new RuntimeException("Internal error"));

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", sessionId))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("Internal error"));
    }
}
