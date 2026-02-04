package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
    "spring.ai.openai.api-key=test-key-for-session",
    "spring.ai.anthropic.api-key=test-key-for-session",
    "spring.ai.google.genai.api-key=test-key-for-session"
})
class SessionPersistenceTest {

    @Autowired
    @SuppressWarnings("rawtypes")
    private SessionRepository sessionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void shouldPersistSessionAttributes() {
        Session session = sessionRepository.createSession();
        SessionDocument document = new SessionDocument("session", "contract.pdf", "application/pdf", 100L);
        AnalysisJob job = new AnalysisJob("session", "doc-1", "user-1");

        session.setAttribute("doc", document);
        session.setAttribute("job", job);
        session.setAttribute("timestamp", Instant.now().toString());
        sessionRepository.save(session);

        Session loaded = sessionRepository.findById(session.getId());
        assertThat((Object) loaded).isNotNull();
        // Session attributes are JSON-serialized; verify data is persisted
        Object docAttr = loaded.getAttribute("doc");
        assertThat(docAttr).isNotNull();
        Object jobAttr = loaded.getAttribute("job");
        assertThat(jobAttr).isNotNull();
        assertThat((Object) loaded.getAttribute("timestamp")).isNotNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldLoadSessionFromRepositorySimulatingAnotherInstance() {
        Session session = sessionRepository.createSession();
        session.setAttribute("value", "alpha");
        sessionRepository.save(session);

        Session retrieved = sessionRepository.findById(session.getId());
        assertThat((Object) retrieved).isNotNull();
        assertThat((Object) retrieved.getAttribute("value")).isEqualTo("alpha");
    }
}
