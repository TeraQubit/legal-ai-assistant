package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

class AnalysisResultStoreTest {

    private AnalysisResultStore store;

    @BeforeEach
    void setUp() {
        store = new AnalysisResultStore();
    }

    @Test
    void addJob_shouldStoreAndRetrieveJob() {
        AnalysisJob job = new AnalysisJob("session-1", "doc-1", "user-1");
        store.addJob(job);

        AnalysisJob retrieved = store.getJob("session-1", "user-1", job.getId());

        assertNotNull(retrieved);
        assertEquals(job.getId(), retrieved.getId());
        assertEquals("doc-1", retrieved.getDocumentId());
    }

    @Test
    void getJob_shouldReturnNullForWrongUser() {
        AnalysisJob job = new AnalysisJob("session-1", "doc-1", "user-1");
        store.addJob(job);

        AnalysisJob retrieved = store.getJob("session-1", "user-2", job.getId());

        assertNull(retrieved);
    }

    @Test
    void getJobs_shouldReturnAllJobsForSession() {
        AnalysisJob job1 = new AnalysisJob("session-1", "doc-1", "user-1");
        AnalysisJob job2 = new AnalysisJob("session-1", "doc-2", "user-1");
        store.addJob(job1);
        store.addJob(job2);

        assertEquals(2, store.getJobs("session-1", "user-1").size());
    }

    @Test
    void updateJob_shouldReplaceStoredJob() {
        AnalysisJob job = new AnalysisJob("session-1", "doc-1", "user-1");
        store.addJob(job);

        job.setErrorMessage("updated");
        store.updateJob("session-1", job);

        AnalysisJob retrieved = store.getJob("session-1", "user-1", job.getId());
        assertEquals("updated", retrieved.getErrorMessage());
    }
}
