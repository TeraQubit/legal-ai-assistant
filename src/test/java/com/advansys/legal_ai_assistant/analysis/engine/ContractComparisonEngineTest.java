package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ComparisonResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ContractComparisonEngineTest {

    @Test
    void compare_shouldDetectDifferences() {
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder builder = Mockito.mock(ChatClient.Builder.class);
        Mockito.when(builder.build()).thenReturn(chatClient);
        Mockito.when(chatClient.prompt().user(Mockito.anyString()).call()
                .entity(ArgumentMatchers.<ParameterizedTypeReference<Object>>any()))
            .thenReturn(null);

        ContractComparisonEngine engine = new ContractComparisonEngine(builder);
        String docA = "Line one\nLine two";
        String docB = "Line one\nLine three";

        ComparisonResult result = engine.compare(docA, docB);

        assertFalse(result.differences().isEmpty());
    }
}
