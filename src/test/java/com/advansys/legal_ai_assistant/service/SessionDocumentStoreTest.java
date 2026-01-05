package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class SessionDocumentStoreTest {

    private SessionDocumentStore store;

    @BeforeEach
    void setUp() {
        store = new SessionDocumentStore();
    }

    @Test
    void addDocument_shouldStoreDocumentForSession() {
        String sessionId = "session-1";
        SessionDocument doc = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 1024);

        store.addDocument(sessionId, doc);

        List<SessionDocument> documents = store.getDocuments(sessionId);
        assertEquals(1, documents.size());
        assertEquals("contract.pdf", documents.get(0).getOriginalFileName());
    }

    @Test
    void addDocument_shouldSupportMultipleDocumentsPerSession() {
        String sessionId = "session-1";
        SessionDocument doc1 = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 1024);
        SessionDocument doc2 = new SessionDocument(sessionId, "reference.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 2048);

        store.addDocument(sessionId, doc1);
        store.addDocument(sessionId, doc2);

        List<SessionDocument> documents = store.getDocuments(sessionId);
        assertEquals(2, documents.size());
    }

    @Test
    void getDocuments_shouldReturnEmptyListForNonExistentSession() {
        List<SessionDocument> documents = store.getDocuments("non-existent-session");
        assertNotNull(documents);
        assertTrue(documents.isEmpty());
    }

    @Test
    void getDocument_shouldReturnDocumentById() {
        String sessionId = "session-1";
        SessionDocument doc = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 1024);
        store.addDocument(sessionId, doc);

        SessionDocument retrieved = store.getDocument(sessionId, doc.getId());

        assertNotNull(retrieved);
        assertEquals(doc.getId(), retrieved.getId());
    }

    @Test
    void getDocument_shouldReturnNullForNonExistentDocument() {
        String sessionId = "session-1";
        SessionDocument retrieved = store.getDocument(sessionId, "non-existent-id");
        assertNull(retrieved);
    }

    @Test
    void addChunk_shouldStoreChunkForSession() {
        String sessionId = "session-1";
        SessionDocumentChunk chunk = new SessionDocumentChunk("doc-1", sessionId, 0, "This is chunk text");

        store.addChunk(sessionId, chunk);

        List<SessionDocumentChunk> chunks = store.getChunks(sessionId);
        assertEquals(1, chunks.size());
        assertEquals("This is chunk text", chunks.get(0).getText());
    }

    @Test
    void getChunks_shouldReturnEmptyListForNonExistentSession() {
        List<SessionDocumentChunk> chunks = store.getChunks("non-existent-session");
        assertNotNull(chunks);
        assertTrue(chunks.isEmpty());
    }

    @Test
    void getChunksForDocument_shouldReturnOnlyChunksForSpecificDocument() {
        String sessionId = "session-1";
        SessionDocumentChunk chunk1 = new SessionDocumentChunk("doc-1", sessionId, 0, "Doc 1 chunk");
        SessionDocumentChunk chunk2 = new SessionDocumentChunk("doc-2", sessionId, 0, "Doc 2 chunk");
        SessionDocumentChunk chunk3 = new SessionDocumentChunk("doc-1", sessionId, 1, "Doc 1 chunk 2");

        store.addChunk(sessionId, chunk1);
        store.addChunk(sessionId, chunk2);
        store.addChunk(sessionId, chunk3);

        List<SessionDocumentChunk> doc1Chunks = store.getChunksForDocument(sessionId, "doc-1");
        assertEquals(2, doc1Chunks.size());
        assertTrue(doc1Chunks.stream().allMatch(c -> c.getDocumentId().equals("doc-1")));
    }

    @Test
    void removeSession_shouldRemoveAllDocumentsAndChunks() {
        String sessionId = "session-1";
        SessionDocument doc = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 1024);
        SessionDocumentChunk chunk = new SessionDocumentChunk(doc.getId(), sessionId, 0, "Chunk text");

        store.addDocument(sessionId, doc);
        store.addChunk(sessionId, chunk);

        store.removeSession(sessionId);

        assertTrue(store.getDocuments(sessionId).isEmpty());
        assertTrue(store.getChunks(sessionId).isEmpty());
    }

    @Test
    void removeDocument_shouldRemoveDocumentAndItsChunks() {
        String sessionId = "session-1";
        SessionDocument doc1 = new SessionDocument(sessionId, "contract.pdf", "application/pdf", 1024);
        SessionDocument doc2 = new SessionDocument(sessionId, "reference.pdf", "application/pdf", 2048);
        SessionDocumentChunk chunk1 = new SessionDocumentChunk(doc1.getId(), sessionId, 0, "Doc 1 chunk");
        SessionDocumentChunk chunk2 = new SessionDocumentChunk(doc2.getId(), sessionId, 0, "Doc 2 chunk");

        store.addDocument(sessionId, doc1);
        store.addDocument(sessionId, doc2);
        store.addChunk(sessionId, chunk1);
        store.addChunk(sessionId, chunk2);

        store.removeDocument(sessionId, doc1.getId());

        List<SessionDocument> documents = store.getDocuments(sessionId);
        assertEquals(1, documents.size());
        assertEquals(doc2.getId(), documents.get(0).getId());

        List<SessionDocumentChunk> chunks = store.getChunks(sessionId);
        assertEquals(1, chunks.size());
        assertEquals(doc2.getId(), chunks.get(0).getDocumentId());
    }

    @Test
    void getAllSessionIds_shouldReturnAllActiveSessionIds() {
        store.addDocument("session-1", new SessionDocument("session-1", "doc1.pdf", "application/pdf", 1024));
        store.addDocument("session-2", new SessionDocument("session-2", "doc2.pdf", "application/pdf", 1024));
        store.addDocument("session-3", new SessionDocument("session-3", "doc3.pdf", "application/pdf", 1024));

        Set<String> sessionIds = store.getAllSessionIds();

        assertEquals(3, sessionIds.size());
        assertTrue(sessionIds.contains("session-1"));
        assertTrue(sessionIds.contains("session-2"));
        assertTrue(sessionIds.contains("session-3"));
    }

    @Test
    void hasDocuments_shouldReturnTrueWhenSessionHasDocuments() {
        String sessionId = "session-1";
        store.addDocument(sessionId, new SessionDocument(sessionId, "doc.pdf", "application/pdf", 1024));

        assertTrue(store.hasDocuments(sessionId));
    }

    @Test
    void hasDocuments_shouldReturnFalseWhenSessionHasNoDocuments() {
        assertFalse(store.hasDocuments("non-existent-session"));
    }

    @Test
    void getDocumentCount_shouldReturnCorrectCount() {
        String sessionId = "session-1";
        store.addDocument(sessionId, new SessionDocument(sessionId, "doc1.pdf", "application/pdf", 1024));
        store.addDocument(sessionId, new SessionDocument(sessionId, "doc2.pdf", "application/pdf", 1024));

        assertEquals(2, store.getDocumentCount(sessionId));
    }

    @Test
    void concurrentAccess_shouldBeSafe() throws InterruptedException {
        String sessionId = "session-concurrent";
        int threadCount = 10;
        int documentsPerThread = 100;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int threadNum = t;
            executor.submit(() -> {
                try {
                    for (int i = 0; i < documentsPerThread; i++) {
                        SessionDocument doc = new SessionDocument(
                            sessionId,
                            "doc-" + threadNum + "-" + i + ".pdf",
                            "application/pdf",
                            1024
                        );
                        store.addDocument(sessionId, doc);

                        SessionDocumentChunk chunk = new SessionDocumentChunk(
                            doc.getId(),
                            sessionId,
                            0,
                            "Chunk content"
                        );
                        store.addChunk(sessionId, chunk);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        // Verify all documents and chunks were added
        List<SessionDocument> documents = store.getDocuments(sessionId);
        List<SessionDocumentChunk> chunks = store.getChunks(sessionId);

        assertEquals(threadCount * documentsPerThread, documents.size());
        assertEquals(threadCount * documentsPerThread, chunks.size());
    }

    @Test
    void isolateSessions_shouldKeepSessionsIndependent() {
        String session1 = "session-1";
        String session2 = "session-2";

        store.addDocument(session1, new SessionDocument(session1, "doc1.pdf", "application/pdf", 1024));
        store.addDocument(session2, new SessionDocument(session2, "doc2.pdf", "application/pdf", 2048));

        // Remove session 1
        store.removeSession(session1);

        // Session 2 should be unaffected
        assertEquals(1, store.getDocuments(session2).size());
        assertTrue(store.getDocuments(session1).isEmpty());
    }
}
