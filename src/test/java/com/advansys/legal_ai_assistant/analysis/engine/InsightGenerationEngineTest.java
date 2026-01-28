package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ContractInsight;
import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class InsightGenerationEngineTest {

    @Test
    void generateInsights_shouldReturnStructuredOutput() {
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder builder = Mockito.mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(chatClient);

        ContractInsight insight = new ContractInsight("summary", List.of(), List.of(), java.util.Map.of(), List.of(), List.of());
        when(chatClient.prompt().user(anyString()).call().entity(ArgumentMatchers.<ParameterizedTypeReference<ContractInsight>>any()))
            .thenReturn(insight);

        InsightGenerationEngine engine = new InsightGenerationEngine(builder);
        ContractInsight result = engine.generateInsights(List.of(), new RiskAssessment(0, null, List.of(), List.of(), List.of(), ""),
            new ContractMetadata(List.of(), null, null, List.of()));

        assertEquals(insight, result);
    }
}
