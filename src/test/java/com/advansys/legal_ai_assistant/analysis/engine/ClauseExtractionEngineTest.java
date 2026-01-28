package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ClauseType;
import com.advansys.legal_ai_assistant.analysis.model.ConfidenceLevel;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ClauseExtractionEngineTest {

    @Test
    void extractClauses_shouldReturnStructuredOutput() {
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder builder = Mockito.mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(chatClient);

        List<Clause> expected = List.of(new Clause(
            UUID.randomUUID(),
            ClauseType.TERMINATION,
            "This agreement may be terminated...",
            0,
            50,
            1,
            ConfidenceLevel.HIGH,
            List.of()
        ));

        when(chatClient.prompt().user(anyString()).call().entity(ArgumentMatchers.<ParameterizedTypeReference<List<Clause>>>any()))
            .thenReturn(expected);

        ClauseExtractionEngine engine = new ClauseExtractionEngine(builder);
        List<Clause> result = engine.extractClauses("Termination clause text");

        assertEquals(1, result.size());
        assertEquals(ClauseType.TERMINATION, result.get(0).type());
    }
}
