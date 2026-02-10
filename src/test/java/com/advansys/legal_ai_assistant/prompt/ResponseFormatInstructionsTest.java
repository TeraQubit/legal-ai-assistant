package com.advansys.legal_ai_assistant.prompt;

import com.advansys.legal_ai_assistant.agent.AgentType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResponseFormatInstructionsTest {

    @Test
    void testContractAnalysisFormatInstructions() {
        String instructions = ResponseFormatInstructions.getFormatInstructions(AgentType.CONTRACT_ANALYSIS);
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains risk analysis formatting keywords
        assertTrue(instructions.contains("Risk"), 
            "Should contain 'Risk' for risk analysis formatting");
        assertTrue(instructions.contains("summary table") || instructions.contains("Risk Summary"), 
            "Should contain risk summary table instructions");
        
        // Verify contains emoji indicators
        assertTrue(instructions.contains("🔴"), "Should contain high risk emoji");
        assertTrue(instructions.contains("🟠"), "Should contain medium-high risk emoji");
        assertTrue(instructions.contains("🟡"), "Should contain medium risk emoji");
        assertTrue(instructions.contains("🟢"), "Should contain low risk emoji");
        
        // Verify contains next steps formatting
        assertTrue(instructions.contains("Recommended Next Steps") || instructions.contains("Next Steps"), 
            "Should contain next steps section instructions");
        
        // Verify contains perspective formatting
        assertTrue(instructions.contains("perspective") || instructions.contains("Perspective"), 
            "Should contain perspective-aware instructions");
        
        // Verify token length (approximate by character count / 4)
        // Contract analysis has the most comprehensive instructions, so we allow up to 2000 tokens
        int approximateTokens = instructions.length() / 4;
        assertTrue(approximateTokens <= 2000, 
            String.format("Instructions should not exceed ~2000 tokens, got approximately %d tokens", approximateTokens));
    }

    @Test
    void testLegalResearchFormatInstructions() {
        String instructions = ResponseFormatInstructions.getFormatInstructions(AgentType.LEGAL_RESEARCH);
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains next steps formatting
        assertTrue(instructions.contains("Recommended Next Steps") || instructions.contains("Next Steps"), 
            "Should contain next steps section instructions");
        
        // Verify does NOT contain risk analysis table formatting
        assertFalse(instructions.contains("Risk Summary") && instructions.contains("🔴") && instructions.contains("🟠"), 
            "Legal research should not contain risk analysis table formatting");
        
        // Verify token length
        int approximateTokens = instructions.length() / 4;
        assertTrue(approximateTokens <= 1000, 
            String.format("Instructions should not exceed ~1000 tokens, got approximately %d tokens", approximateTokens));
    }

    @Test
    void testGeneralLegalFormatInstructions() {
        String instructions = ResponseFormatInstructions.getFormatInstructions(AgentType.GENERAL_LEGAL);
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains common formatting instructions
        assertTrue(instructions.contains("markdown") || instructions.contains("headings") || instructions.contains("bold"), 
            "Should contain common formatting instructions");
        
        // Verify token length
        int approximateTokens = instructions.length() / 4;
        assertTrue(approximateTokens <= 1000, 
            String.format("Instructions should not exceed ~1000 tokens, got approximately %d tokens", approximateTokens));
    }

    @Test
    void testDocumentDraftingFormatInstructions() {
        String instructions = ResponseFormatInstructions.getFormatInstructions(AgentType.DOCUMENT_DRAFTING);
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains common formatting instructions
        assertTrue(instructions.contains("markdown") || instructions.contains("headings") || instructions.contains("bold"), 
            "Should contain common formatting instructions");
        
        // Verify token length
        int approximateTokens = instructions.length() / 4;
        assertTrue(approximateTokens <= 1000, 
            String.format("Instructions should not exceed ~1000 tokens, got approximately %d tokens", approximateTokens));
    }

    @Test
    void testSynthesizerInstructions() {
        String instructions = ResponseFormatInstructions.getSynthesizerInstructions();
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains synthesis-specific formatting rules
        assertTrue(instructions.contains("synthesizer") || instructions.contains("Synthesizer") 
            || instructions.contains("combining") || instructions.contains("unified"), 
            "Should contain synthesis-specific instructions");
        
        // Verify mentions markdown elements
        assertTrue(instructions.contains("markdown") || instructions.contains("headings") || instructions.contains("table"), 
            "Should contain markdown formatting guidance");
        
        // Verify token length
        int approximateTokens = instructions.length() / 4;
        assertTrue(approximateTokens <= 1000, 
            String.format("Instructions should not exceed ~1000 tokens, got approximately %d tokens", approximateTokens));
    }

    @Test
    void testCommonInstructions() {
        String instructions = ResponseFormatInstructions.getCommonInstructions();
        
        // Verify non-null and non-empty
        assertNotNull(instructions);
        assertFalse(instructions.isEmpty());
        
        // Verify contains formatting rules
        assertTrue(instructions.contains("markdown") || instructions.contains("headings"), 
            "Should contain markdown formatting rules");
        
        // Verify contains verbosity guidelines
        assertTrue(instructions.contains("verbosity") || instructions.contains("Verbosity") 
            || instructions.contains("analytical") || instructions.contains("concise"), 
            "Should contain verbosity guidelines");
    }

    @Test
    void testAllAgentTypesReturnValidInstructions() {
        for (AgentType agentType : AgentType.values()) {
            if (agentType == AgentType.ORCHESTRATOR) {
                // Orchestrator doesn't use the standard formatting instructions
                continue;
            }
            
            String instructions = ResponseFormatInstructions.getFormatInstructions(agentType);
            assertNotNull(instructions, 
                String.format("Instructions for %s should not be null", agentType));
            assertFalse(instructions.isEmpty(), 
                String.format("Instructions for %s should not be empty", agentType));
        }
    }
}
