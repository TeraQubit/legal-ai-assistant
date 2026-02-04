package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import com.advansys.legal_ai_assistant.util.SessionIdUtils;
import com.advansys.legal_ai_assistant.service.*;
import org.junit.jupiter.api.*;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the session document feature.
 * Tests the full flow: upload → process → retrieve → context injection.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@WithMockUser(username = "admin")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SessionDocumentIntegrationTest {

    private static Path tempDir;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SessionDocumentStore documentStore;

    @Autowired
    private SessionDocumentIngestionService ingestionService;

    @Autowired
    private SessionDocumentRetrievalService retrievalService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private EmbeddingModel embeddingModel;

    @MockBean
    private GeminiPDFExtractionService geminiPDFExtractionService;

    private static final String TEST_SESSION_ID = "test-session-123";
    private String userSessionId;
    private String testUserId;

    @BeforeAll
    static void setUpClass() throws IOException {
        tempDir = Files.createTempDirectory("session-docs-test");
    }

    @BeforeEach
    void setUpUser() {
        User user = userRepository.findByUsername("admin").orElseGet(() -> {
            User created = new User();
            created.setUsername("admin");
            created.setPassword(passwordEncoder.encode("legal-ai-2024"));
            created.setEnabled(true);
            return userRepository.save(created);
        });
        userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), TEST_SESSION_ID);
        testUserId = user.getId().toString();
    }

    @AfterAll
    static void tearDownClass() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            Files.walk(tempDir)
                .sorted((a, b) -> -a.compareTo(b))
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException ignored) {}
                });
        }
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) throws IOException {
        // Create temp directory for tests if not exists
        if (tempDir == null) {
            tempDir = Files.createTempDirectory("session-docs-test");
        }
        registry.add("legal.session-documents.max-per-session", () -> "3");
        registry.add("legal.session-documents.max-size", () -> "10485760");
        registry.add("legal.session-documents.storage-path", () -> tempDir.toString());
        registry.add("spring.ai.openai.api-key", () -> "test-key");
        registry.add("spring.ai.google.genai.project-id", () -> "test-project");
        registry.add("spring.ai.google.genai.location", () -> "test-location");
        registry.add("spring.ai.google.genai.enabled", () -> "false");
    }

    @BeforeEach
    void setUp() {
        // Clear any existing data
        documentStore.removeSession(userSessionId);

        // Mock embedding model to return random embeddings
        when(embeddingModel.embed(anyString())).thenAnswer(invocation -> {
            float[] embedding = new float[1536];
            String seed = String.valueOf(invocation.getArgument(0, String.class));
            Random random = new Random(seed.hashCode());
            for (int i = 0; i < embedding.length; i++) {
                embedding[i] = random.nextFloat();
            }
            return embedding;
        });
    }

    @AfterEach
    void tearDown() {
        documentStore.removeSession(userSessionId);
    }

    @Test
    @DisplayName("Should upload and process a plain text document")
    void shouldUploadAndProcessTextDocument() throws Exception {
        // Arrange - use content longer than chunk size (1000 chars) to ensure chunking
        StringBuilder contentBuilder = new StringBuilder();
        contentBuilder.append("EMPLOYMENT CONTRACT\n\n");
        contentBuilder.append("This Employment Agreement is entered into as of January 1, 2025, ");
        contentBuilder.append("by and between ABC Corporation, a Delaware corporation (the \"Company\"), ");
        contentBuilder.append("and John Smith (the \"Employee\"). The Employee agrees to perform such duties ");
        contentBuilder.append("as are customarily associated with the position of Senior Software Engineer. ");
        contentBuilder.append("The Employee shall report directly to the Chief Technology Officer and shall ");
        contentBuilder.append("perform all duties in a professional and competent manner. The Company agrees ");
        contentBuilder.append("to pay the Employee a base salary of $150,000 per year, payable in accordance ");
        contentBuilder.append("with the Company's standard payroll practices. In addition, the Employee shall ");
        contentBuilder.append("be eligible for an annual bonus of up to 20% of base salary based on performance. ");
        contentBuilder.append("The Employee shall be entitled to participate in all employee benefit plans and ");
        contentBuilder.append("programs generally made available to similarly situated employees. This includes ");
        contentBuilder.append("health insurance, dental coverage, vision benefits, and 401(k) retirement plan ");
        contentBuilder.append("with company matching. The Employee shall be entitled to 20 days of paid vacation ");
        contentBuilder.append("per year, plus all federal holidays observed by the Company. Either party may ");
        contentBuilder.append("terminate this Agreement at any time, with or without cause, upon thirty days ");
        contentBuilder.append("written notice to the other party. This Agreement shall be governed by the laws ");
        contentBuilder.append("of the State of California without regard to conflict of law principles.\n\n");
        contentBuilder.append("IN WITNESS WHEREOF, the parties have executed this Agreement as of the date ");
        contentBuilder.append("first written above. This document represents the entire agreement between the ");
        contentBuilder.append("parties and supersedes all prior negotiations and agreements.");

        String content = contentBuilder.toString();
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "contract.txt",
            "text/plain",
            content.getBytes(StandardCharsets.UTF_8)
        );

        // Act
        MvcResult result = mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fileName").value("contract.txt"))
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andReturn();

        // Assert - verify document is stored
        List<SessionDocument> documents = ingestionService.getSessionDocuments(userSessionId, testUserId);
        assertThat(documents).hasSize(1);
        assertThat(documents.get(0).getOriginalFileName()).isEqualTo("contract.txt");
        assertThat(documents.get(0).getStatus()).isEqualTo(ProcessingStatus.COMPLETED);
        assertThat(documents.get(0).getChunkCount()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Should retrieve context for session documents")
    void shouldRetrieveContextForSessionDocuments() throws Exception {
        // Arrange - upload a document first
        String content = "This employment contract states that the employee must provide two weeks notice before resignation. " +
            "The salary is $75,000 per year with annual reviews. Benefits include health insurance and 401k matching.";
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "employment-contract.txt",
            "text/plain",
            content.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Act - retrieve context
        String query = "What is the salary and notice period?";
        String context = retrievalService.retrieveSessionContext(userSessionId, testUserId, query);

        // Assert
        assertThat(context).isNotNull();
        assertThat(context).isNotEmpty();
        assertThat(retrievalService.hasSessionDocuments(userSessionId, testUserId)).isTrue();
    }

    @Test
    @DisplayName("Should list session documents")
    void shouldListSessionDocuments() throws Exception {
        // Arrange - upload two documents
        MockMultipartFile file1 = new MockMultipartFile(
            "file", "doc1.txt", "text/plain", "First document content".getBytes());
        MockMultipartFile file2 = new MockMultipartFile(
            "file", "doc2.txt", "text/plain", "Second document content".getBytes());

        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file1)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk());

        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file2)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk());

        // Act & Assert
        mockMvc.perform(get("/api/session/documents/{sessionId}", TEST_SESSION_ID))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("Should delete a document")
    void shouldDeleteDocument() throws Exception {
        // Arrange - upload a document
        MockMultipartFile file = new MockMultipartFile(
            "file", "to-delete.txt", "text/plain", "Content to delete".getBytes());

        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk());

        List<SessionDocument> documents = ingestionService.getSessionDocuments(userSessionId, testUserId);
        assertThat(documents).hasSize(1);
        String documentId = documents.get(0).getId();

        // Act
        mockMvc.perform(delete("/api/session/documents/{sessionId}/{documentId}", TEST_SESSION_ID, documentId))
            .andExpect(status().isNoContent());

        // Assert
        List<SessionDocument> remainingDocs = ingestionService.getSessionDocuments(userSessionId, testUserId);
        assertThat(remainingDocs).isEmpty();
    }

    @Test
    @DisplayName("Should clear all session documents")
    void shouldClearAllSessionDocuments() throws Exception {
        // Arrange - upload multiple documents
        for (int i = 1; i <= 3; i++) {
            MockMultipartFile file = new MockMultipartFile(
                "file", "doc" + i + ".txt", "text/plain", ("Content " + i).getBytes());
            mockMvc.perform(multipart("/api/session/documents/upload")
                    .file(file)
                    .param("sessionId", TEST_SESSION_ID))
                .andExpect(status().isOk());
        }

        assertThat(ingestionService.getSessionDocuments(userSessionId, testUserId)).hasSize(3);

        // Act
        mockMvc.perform(delete("/api/session/documents/{sessionId}", TEST_SESSION_ID))
            .andExpect(status().isNoContent());

        // Assert
        assertThat(ingestionService.getSessionDocuments(userSessionId, testUserId)).isEmpty();
        assertThat(retrievalService.hasSessionDocuments(userSessionId, testUserId)).isFalse();
    }

    @Test
    @DisplayName("Should reject unsupported file types")
    void shouldRejectUnsupportedFileTypes() throws Exception {
        // Arrange
        MockMultipartFile file = new MockMultipartFile(
            "file", "script.exe", "application/octet-stream", "binary content".getBytes());

        // Act & Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Unsupported file type")));
    }

    @Test
    @DisplayName("Should enforce maximum documents per session")
    void shouldEnforceMaxDocumentsPerSession() throws Exception {
        // Arrange - upload max number of documents (3 in test config)
        for (int i = 1; i <= 3; i++) {
            MockMultipartFile file = new MockMultipartFile(
                "file", "doc" + i + ".txt", "text/plain", ("Content " + i).getBytes());
            mockMvc.perform(multipart("/api/session/documents/upload")
                    .file(file)
                    .param("sessionId", TEST_SESSION_ID))
                .andExpect(status().isOk());
        }

        // Act - try to upload one more
        MockMultipartFile extraFile = new MockMultipartFile(
            "file", "extra.txt", "text/plain", "Extra content".getBytes());

        // Assert
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(extraFile)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Maximum documents per session")));
    }

    @Test
    @DisplayName("Should handle empty session context gracefully")
    void shouldHandleEmptySessionContextGracefully() {
        // Arrange - no documents uploaded
        String emptySessionId = SessionIdUtils.buildUserSessionId(UUID.fromString(testUserId), "empty-session-456");

        // Act & Assert
        assertThat(retrievalService.hasSessionDocuments(emptySessionId, testUserId)).isFalse();
        String context = retrievalService.retrieveSessionContext(emptySessionId, testUserId, "any query");
        assertThat(context).isNull();
    }

    @Test
    @DisplayName("Should handle concurrent uploads to different sessions")
    void shouldHandleConcurrentUploadsToDifferentSessions() throws Exception {
        // Arrange
        String rawSession1 = "session-concurrent-1";
        String rawSession2 = "session-concurrent-2";
        String session1 = SessionIdUtils.buildUserSessionId(UUID.fromString(testUserId), rawSession1);
        String session2 = SessionIdUtils.buildUserSessionId(UUID.fromString(testUserId), rawSession2);

        try {
            MockMultipartFile file1 = new MockMultipartFile(
                "file", "session1-doc.txt", "text/plain", "Session 1 content".getBytes());
            MockMultipartFile file2 = new MockMultipartFile(
                "file", "session2-doc.txt", "text/plain", "Session 2 content".getBytes());

            // Act - upload to both sessions
            mockMvc.perform(multipart("/api/session/documents/upload")
                    .file(file1)
                    .param("sessionId", rawSession1))
                .andExpect(status().isOk());

            mockMvc.perform(multipart("/api/session/documents/upload")
                    .file(file2)
                    .param("sessionId", rawSession2))
                .andExpect(status().isOk());

            // Assert - documents are isolated
            List<SessionDocument> session1Docs = ingestionService.getSessionDocuments(session1, testUserId);
            List<SessionDocument> session2Docs = ingestionService.getSessionDocuments(session2, testUserId);

            assertThat(session1Docs).hasSize(1);
            assertThat(session1Docs.get(0).getOriginalFileName()).isEqualTo("session1-doc.txt");

            assertThat(session2Docs).hasSize(1);
            assertThat(session2Docs.get(0).getOriginalFileName()).isEqualTo("session2-doc.txt");

        } finally {
            documentStore.removeSession(session1);
            documentStore.removeSession(session2);
        }
    }

    @Test
    @DisplayName("Should persist chunks with embeddings")
    void shouldPersistChunksWithEmbeddings() throws Exception {
        // Arrange - use content longer than chunk size (1000 chars)
        StringBuilder contentBuilder = new StringBuilder();
        contentBuilder.append("SECTION 1: DEFINITIONS AND INTERPRETATIONS\n\n");
        contentBuilder.append("In this Agreement, unless the context otherwise requires, the following terms ");
        contentBuilder.append("shall have the meanings set forth below. 'Agreement' means this legal document ");
        contentBuilder.append("including all schedules, exhibits, and amendments thereto. 'Effective Date' means ");
        contentBuilder.append("the date on which this Agreement comes into force and effect. 'Party' means either ");
        contentBuilder.append("the Company or the Employee individually, and 'Parties' means both of them together. ");
        contentBuilder.append("'Confidential Information' means any and all information, whether written or oral, ");
        contentBuilder.append("that is disclosed by one Party to the other in connection with this Agreement. ");
        contentBuilder.append("'Intellectual Property' means all patents, trademarks, copyrights, trade secrets, ");
        contentBuilder.append("and other proprietary rights. 'Term' means the duration of this Agreement.\n\n");
        contentBuilder.append("SECTION 2: OBLIGATIONS AND RESPONSIBILITIES\n\n");
        contentBuilder.append("Each Party agrees to perform its obligations under this Agreement in good faith ");
        contentBuilder.append("and in accordance with applicable laws and regulations. The Company shall provide ");
        contentBuilder.append("the Employee with all necessary resources and support to perform their duties. ");
        contentBuilder.append("The Employee shall devote their full working time and attention to the business ");
        contentBuilder.append("of the Company and shall not engage in any other business activities without ");
        contentBuilder.append("prior written consent from the Company. Both Parties agree to maintain the ");
        contentBuilder.append("confidentiality of all proprietary information and trade secrets.\n\n");
        contentBuilder.append("SECTION 3: COMPENSATION AND BENEFITS\n\n");
        contentBuilder.append("The Company agrees to pay the Employee a base salary and provide benefits in ");
        contentBuilder.append("accordance with the Company's standard policies and procedures.");

        String content = contentBuilder.toString();
        MockMultipartFile file = new MockMultipartFile(
            "file", "multi-chunk.txt", "text/plain", content.getBytes());

        // Act
        mockMvc.perform(multipart("/api/session/documents/upload")
                .file(file)
                .param("sessionId", TEST_SESSION_ID))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Assert
        List<SessionDocument> documents = ingestionService.getSessionDocuments(userSessionId, testUserId);
        assertThat(documents).hasSize(1);

        SessionDocument doc = documents.get(0);
        assertThat(doc.getChunkCount()).isGreaterThan(0);

        // Verify we can retrieve context (which uses embeddings)
        String context = retrievalService.retrieveSessionContext(userSessionId, testUserId, "legal document");
        assertThat(context).isNotNull();
        assertThat(context).isNotEmpty();
    }
}
