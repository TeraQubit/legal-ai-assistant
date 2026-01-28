package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ClauseType;
import com.advansys.legal_ai_assistant.analysis.model.ConfidenceLevel;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskScoringEngineTest {

    @Test
    void scoreRisks_shouldCalculateOverallScore() {
        ContractAnalysisConfig config = new ContractAnalysisConfig();
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder builder = Mockito.mock(ChatClient.Builder.class);
        Mockito.when(builder.build()).thenReturn(chatClient);

        RiskScoringEngine engine = new RiskScoringEngine(config, builder);

        Clause clause = new Clause(UUID.randomUUID(), ClauseType.LIABILITY, "Liability clause", 0, 10, null,
            ConfidenceLevel.HIGH, List.of());

        RiskAssessment assessment = engine.scoreRisks(List.of(clause), "text");

        assertTrue(assessment.overallScore() > 0);
        assertEquals(1, assessment.clauseRisks().size());
    }
}
