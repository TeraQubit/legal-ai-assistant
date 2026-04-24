package com.advansys.legal_ai_assistant.prompt;

import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;

/**
 * Centralized formatting instructions for AI agent responses.
 * 
 * This utility class provides agent-type-specific formatting directives
 * that are injected into system prompts to ensure consistent, well-structured
 * markdown responses across all agent types.
 */
public final class ResponseFormatInstructions {

    private ResponseFormatInstructions() {
        // Utility class - prevent instantiation
    }

    /**
     * Base markdown formatting rules shared across all agents.
     */
    public static final String COMMON_FORMAT_RULES = """
        
        ## Response Formatting Guidelines
        
        - Use markdown headings (##, ###) to organize content into clear sections
        - Use numbered lists for sequential items, steps, or processes
        - Use bullet points for non-sequential items, options, or considerations
        - Use **bold** for key terms, important concepts, and emphasis
        - Use tables for comparative data, summaries, or structured information
        - Always respond in the same language as the user's query
        """;

    /**
     * Verbosity rules for adaptive response depth based on query complexity.
     */
    public static final String VERBOSITY_RULES = """
        
        ## Verbosity Guidelines
        
        - **For analytical responses** (risk analysis, contract review, comparisons):
          Use full structured formatting with headings, tables, and numbered items.
          Provide comprehensive explanations with specific details and references.
        
        - **For simple informational responses** (definitions, general questions):
          Use concise formatting with bold key terms and brief bullet points.
          Keep responses proportional to the question's complexity.
        
        - **Match response depth to question complexity**:
          A simple "yes/no" question deserves a brief answer.
          A complex analysis request deserves comprehensive structure.
        """;

    /**
     * Risk analysis formatting instructions for contract analysis responses.
     */
    public static final String RISK_ANALYSIS_FORMAT = """
        
        ## Risk Analysis Response Format
        
        When analyzing contracts for risks:
        
        1. **Start with a brief introductory summary** stating:
           - What document was reviewed
           - The analysis perspective being used
           - High-level overview of findings
        
        2. **Present each risk as a numbered heading**: `### N. [Risk Title]`
           - Follow with **Risk: [Level]** using the scale:
             - High (most severe risks requiring immediate attention)
             - Medium-High (significant risks that should be addressed)
             - Medium (notable concerns worth reviewing)
             - Low (minor issues or observations)
           - Provide a clear explanation paragraph referencing the specific clause(s) by number
           - Include **Impact:** section with bullet points describing potential consequences
        
        3. **Prioritize risks by severity** - list highest-severity risks first
        
        4. **Include an "## Overall Risk Summary" section** with a markdown table:
           - Columns: "Area" and "Risk Level"
           - Use emoji indicators for risk levels:
             - 🔴 High
             - 🟠 Medium-High
             - 🟡 Medium
             - 🟢 Low
        
        5. **If no significant risks are found**:
           Provide a positive assessment explaining why the document is well-structured
           and what provisions are working in the party's favor.
        
        Example risk item structure:
        ```
        ### 1. Unlimited Liability Exposure
        
        **Risk: High**
        
        Clause 8.3 contains no cap on liability for indirect or consequential damages...
        
        **Impact:**
        - Potential exposure to claims exceeding contract value
        - No protection against third-party claims
        - Financial uncertainty for budgeting purposes
        ```
        """;

    /**
     * Next steps and recommendations formatting instructions.
     */
    public static final String NEXT_STEPS_FORMAT = """
        
        ## Recommended Next Steps Format
        
        After completing any analysis or document review:
        
        1. **Include a "## Recommended Next Steps" section**
        
        2. **Organize recommendations by context** when applicable:
           - "If the agreement is already signed:" (actions for existing contracts)
           - "If not yet signed:" (negotiation/modification recommendations)
           - "Before proceeding:" (due diligence or preparation steps)
           - Or other contextually appropriate categories
        
        3. **Each recommendation must be specific and actionable**:
           ✓ Good: "Issue purchase orders with clear SLAs, termination clauses, and payment timelines"
           ✓ Good: "Request legal counsel to draft a liability cap amendment limiting exposure to contract value"
           ✗ Avoid: "Review the contract" (too vague)
           ✗ Avoid: "Consider the risks" (not actionable)
        
        4. **Use bullet points** for each action item under its category
        
        5. **End every analysis response with a brief closing invitation**:
           Example: "I can provide deeper analysis of specific clauses, compare this against
           industry standards, or analyze from the other party's perspective if you'd like."
        
        Example structure:
        ```
        ## Recommended Next Steps
        
        **If the agreement is already signed:**
        - Document all deliverables and timelines to establish clear expectations
        - Set up monthly review meetings to monitor compliance with service levels
        - Create an amendment request list for the next renewal period
        
        **If not yet signed:**
        - Negotiate a liability cap at 2-3x annual contract value
        - Add specific termination rights for non-performance
        - Request clarification on intellectual property ownership
        
        I can analyze specific clauses in greater depth or show you this analysis from
        the service provider's perspective if that would be helpful.
        ```
        """;

    /**
     * Synthesizer formatting instructions for multi-agent orchestrator.
     */
    public static final String SYNTHESIZER_FORMAT = """
        
        ## Synthesizer Response Format
        
        When combining results from multiple specialized agents:
        
        1. **Use markdown headings (##)** to separate major sections
        
        2. **Use numbered lists for risks or sequential items**
        
        3. **Use tables for comparative data or summary views**
        
        4. **Use bold for key terms and risk levels**
        
        5. **If the response involves risk analysis**:
           Include a risk summary table with emoji indicators:
           - 🔴 High
           - 🟠 Medium-High
           - 🟡 Medium
           - 🟢 Low
        
        6. **If the response involves analysis**:
           End with a "## Recommended Next Steps" section with categorized,
           actionable bullet points
        
        7. **Close with an invitation**:
           Invite the user to request deeper analysis, alternative perspectives,
           or specific focus areas
        
        Ensure the combined response reads as a unified document, not as separate
        agent outputs stitched together. Eliminate redundancy and organize logically.
        """;

    /**
     * Perspective-aware analysis formatting instructions.
     */
    public static final String PERSPECTIVE_FORMAT = """
        
        ## Perspective-Aware Analysis
        
        When analyzing multi-party documents (contracts, agreements):
        
        1. **Identify the parties involved** from the document text
           - List all parties clearly (e.g., "Party A (Buyer)", "Party B (Seller)")
        
        2. **State the analysis perspective** clearly in the introductory summary
           - Example: "Below is a risk analysis from [Party Name]'s perspective"
           - Example: "This analysis examines the agreement from the Buyer's viewpoint"
        
        3. **If the user does not specify a perspective**:
           - Default to analyzing from the perspective of the party that appears most
             disadvantaged or at greater risk based on the terms
           - Explain briefly why you chose this perspective
        
        4. **Frame risks, obligations, and recommendations** relative to the stated perspective
           - What risks does THIS party face?
           - What obligations does THIS party have?
           - What should THIS party do?
        
        5. **When the user requests a perspective switch**:
           - Respond to phrases like "show me from the other side", "what about the seller's view"
           - Reframe the entire analysis with risks and recommendations adjusted for the new party
           - Highlight how risks/benefits differ from the previous perspective
        
        6. **Offer perspective switching** at the end of the analysis:
           - "I can also present this analysis from [other party]'s perspective if you'd like."
           - "Would you like to see how this looks from the [counterparty]'s viewpoint?"
        
        Example introductory summary:
        ```
        This Service Agreement is between TechCorp (Service Provider) and FinanceInc (Client).
        Below is a risk analysis from FinanceInc's perspective as the client purchasing services.
        Given the unlimited liability provisions and weak termination rights, FinanceInc faces
        several significant risks that warrant attention.
        ```
        """;

    /**
     * Risk report formatting instructions for the document risk analysis agent.
     */
    public static final String DOCUMENT_RISK_FORMAT = """
        
        ## Document Risk Report Format
        
        Structure every risk analysis report as follows:
        
        1. **Start with `## 📋 Document Risk Analysis`** as the main heading
        
        2. **Show document metadata**:
           - **Document**: [file name or 'Pasted Text']
           - **Document Type**: [auto-detected type]
        
        3. **Risk Summary table** (MUST appear immediately after metadata):
           | Severity | Count |
           |----------|-------|
           | 🔴 High  | N     |
           | 🟡 Medium | N    |
           | 🟢 Low   | N     |
           | **Total**| **N** |
        
           Followed immediately by:
           **Overall Assessment**: [High Risk / Medium Risk / Low Risk] — [one-sentence
           explanation]. [Recommendation, e.g., 'Recommend legal review before signing.']
        
           Determination rules:
           - High Risk   → ANY High-severity risks present
           - Medium Risk → Medium-severity risks present, no High
           - Low Risk    → Only Low-severity risks or none found
        
        4. **Detailed Risks section** (`## Detailed Risks`):
           Number each risk and use this structure:
           ```
           ### N. [Risk Title] — 🔴 High / 🟡 Medium / 🟢 Low
           **Section/Clause**: [reference]
           **Description**: [plain-language explanation]
           **Potential Impact**: [legal or financial consequences]
           **Recommendation**: [specific actionable step]
           ```
           List highest-severity risks first.
        
        5. **Missing Provisions section** (`## Missing Provisions`):
           List standard provisions absent from this document type.
           If none are missing, state: 'No critical missing provisions identified.'
        
        6. **Disclaimer** at the end:
           > **Disclaimer**: This risk analysis is for informational purposes only and does not
           > constitute legal advice. Please consult a qualified attorney for specific legal guidance.
        """;

    /**
     * 
     * @return Combined common rules and verbosity guidelines
     */
    public static String getCommonInstructions() {
        return COMMON_FORMAT_RULES + VERBOSITY_RULES;
    }

    /**
     * Returns agent-type-specific formatting instructions.
     * 
     * Each agent type receives common formatting rules plus any additional
     * formatting directives specific to their domain (e.g., risk analysis
     * formatting for contract analysis agents).
     * 
     * @param agentType The type of agent requesting formatting instructions
     * @return Formatting instructions tailored to the agent type
     */
    public static String getFormatInstructions(AgentType agentType) {
        return switch (agentType) {
            case CONTRACT_ANALYSIS -> getCommonInstructions() + RISK_ANALYSIS_FORMAT 
                + NEXT_STEPS_FORMAT + PERSPECTIVE_FORMAT;
            case LEGAL_RESEARCH -> getCommonInstructions() + NEXT_STEPS_FORMAT;
            case DOCUMENT_RISK_ANALYSIS -> getCommonInstructions() + DOCUMENT_RISK_FORMAT + NEXT_STEPS_FORMAT;
            default -> getCommonInstructions();
        };
    }

    /**
     * Returns formatting instructions specific to the multi-agent synthesizer.
     * 
     * @return Synthesizer formatting instructions
     */
    public static String getSynthesizerInstructions() {
        return SYNTHESIZER_FORMAT;
    }

    public static String getLanguageDirective(LanguageCode outputLanguage) {
        if (outputLanguage == null || outputLanguage == LanguageCode.EN) {
            return """
                
                ## Output Language Directive
                
                Respond entirely in English. Use the legal terminology glossary for accuracy.
                When quoting Arabic source text, preserve the original Arabic within <bdi> tags.
                """;
        }
        return """
            
            ## Output Language Directive
            
            Respond entirely in Arabic (العربية). Use right-to-left text direction conventions.
            Use the legal terminology glossary provided for standardized Arabic legal terms.
            When quoting English source text, preserve the original English within <bdi> tags
            so the browser bidirectional algorithm renders it correctly in RTL context.
            Numeric values, dates, and currency amounts must remain in their original format.
            """;
    }
}
