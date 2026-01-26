package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SessionDocumentStoreIsolationTest {

    @Test
    void getDocuments_shouldFilterByUserId() {
        SessionDocumentStore store = new SessionDocumentStore();

        SessionDocument docUserA = new SessionDocument("session-1", "user-a", "a.pdf", "application/pdf", 10);
        SessionDocument docUserB = new SessionDocument("session-1", "user-b", "b.pdf", "application/pdf", 10);

        store.addDocument("session-1", "user-a", docUserA);
        store.addDocument("session-1", "user-b", docUserB);

        List<SessionDocument> userADocs = store.getDocuments("session-1", "user-a");
        List<SessionDocument> userBDocs = store.getDocuments("session-1", "user-b");

        assertThat(userADocs).hasSize(1);
        assertThat(userADocs.get(0).getOriginalFileName()).isEqualTo("a.pdf");
        assertThat(userBDocs).hasSize(1);
        assertThat(userBDocs.get(0).getOriginalFileName()).isEqualTo("b.pdf");
    }

    @Test
    void getChunks_shouldFilterByUserId() {
        SessionDocumentStore store = new SessionDocumentStore();

        SessionDocumentChunk chunkA = new SessionDocumentChunk("doc-a", "session-1", 0, "text-a");
        chunkA.setUserId("user-a");
        SessionDocumentChunk chunkB = new SessionDocumentChunk("doc-b", "session-1", 0, "text-b");
        chunkB.setUserId("user-b");

        store.addChunk("session-1", "user-a", chunkA);
        store.addChunk("session-1", "user-b", chunkB);

        List<SessionDocumentChunk> userAChunks = store.getChunks("session-1", "user-a");
        List<SessionDocumentChunk> userBChunks = store.getChunks("session-1", "user-b");

        assertThat(userAChunks).hasSize(1);
        assertThat(userAChunks.get(0).getText()).isEqualTo("text-a");
        assertThat(userBChunks).hasSize(1);
        assertThat(userBChunks.get(0).getText()).isEqualTo("text-b");
    }
}
