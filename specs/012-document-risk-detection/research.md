# Research: Legal Document Risk Detection

**Feature**: 012-document-risk-detection
**Date**: 2026-03-29

## Research Task 1: New Agent vs. Extending ContractAnalysisAgent

**Question**: Should we create a new agent or extend the existing ContractAnalysisAgent?

**Decision**: Create a new `DocumentRiskAnalysisAgent` as a separate agent.

**Rationale**:
- The existing `ContractAnalysisAgent` is optimized for contract-specific analysis (parties, payment terms, scope of work, etc.) with its own system prompt and formatting.
- Document risk detection needs to handle a broader range of document types (handbooks, ToS, compliance docs, policies) with type-adaptive criteria.
- Separating concerns allows each agent to be independently evolved.
- The routing workflow already supports agent selection, so adding a new agent type is straightforward.
- Users asking "analyze this contract" should still get the contract-focused analysis; users asking "what are the risks" should get the risk-focused analysis.

**Alternatives considered**:
- **Extend ContractAnalysisAgent**: Rejected — would bloat the system prompt and conflate two different analysis modes (contract review vs. risk detection).
- **Add risk detection to all agents**: Rejected — duplicates logic across agents. A dedicated agent keeps it centralized.
- **Use a service layer instead of an agent**: Rejected — the agent pattern is well-established in the codebase, and using it keeps the architecture consistent.

## Research Task 2: How Document Content Reaches the Agent

**Question**: How will the risk analysis agent receive the full document content?

**Decision**: Leverage the existing document memory injection pipeline (no changes needed).

**Rationale**:
- When a user uploads a document, `SessionDocumentIngestionService` extracts text, chunks it, and stores it in `SessionDocumentStore`.
- When the user sends a message, `MemoryManager` → `SessionDocumentMemoryProvider` retrieves relevant chunks via semantic search and injects them as system messages.
- The `SessionDocumentMemoryProvider` has explicit document reference detection: if the user mentions "the document", "this file", "summarize", etc., it lowers the relevance threshold to 0.2, effectively including most of the document content.
- The `AbstractLegalAgent.buildMessages()` method includes these context messages in the prompt to the LLM.
- **No changes to the document pipeline are needed** — the new agent will receive document content through the same mechanism as all other agents.

**Key concern**: For very long documents, the semantic search may not include ALL content. However, the existing system already handles this with fallback mechanisms (document headers + first chunks always included). For risk analysis, the AI model can note when context appears incomplete.

## Research Task 3: Routing to Risk Analysis Agent

**Question**: How should the routing workflow detect that a user wants risk analysis?

**Decision**: Update `RoutingWorkflow` to add the new `DOCUMENT_RISK_ANALYSIS` agent type with keyword-based routing hints.

**Detection signals**:
1. **Keywords in the user's message**: "risk", "risks", "risk analysis", "risk assessment", "detect risks", "identify risks", "flag risks", "risky clauses", "potential issues", "red flags", "concerns in this document"
2. **Document reference + risk intent**: When the user has uploaded a document AND their message contains risk-related keywords
3. **Explicit requests**: "Analyze this document for risks", "What are the risks?", "Risk report"

**Routing rules**:
- If message contains risk keywords → route to `DOCUMENT_RISK_ANALYSIS`
- If message is about contract review/analysis (without risk focus) → route to `CONTRACT_ANALYSIS` (existing behavior)
- This distinction allows users to choose between a focused risk report and a general contract analysis

**Alternatives considered**:
- **Always route document-related queries to risk agent**: Rejected — breaks existing contract analysis flow.
- **Use a sub-routing step within ContractAnalysisAgent**: Rejected — over-complicates the agent.

## Research Task 4: Risk Report Output Format

**Question**: What should the structured risk report look like?

**Decision**: Use a markdown-formatted report with two sections: detailed risk items and a summary table.

**Format**:
```markdown
## 📋 Document Risk Analysis

**Document**: [filename or "Pasted Text"]
**Document Type**: [auto-detected: Contract / Policy / Handbook / ToS / Notice / Compliance Filing / Other]
**Analysis Date**: [current date]

---

### Risk Summary

| Severity | Count |
|----------|-------|
| 🔴 High  | X     |
| 🟡 Medium | X    |
| 🟢 Low   | X     |
| **Total** | **X** |

**Overall Assessment**: [High Risk / Medium Risk / Low Risk] — [brief explanation]

---

### Detailed Risks

#### Risk 1: [Risk Title] — 🔴 High
**Section/Clause**: [reference to document section]
**Description**: [what the risk is]
**Potential Impact**: [what could go wrong]
**Recommendation**: [what to do about it]

#### Risk 2: [Risk Title] — 🟡 Medium
...

---

### Missing Provisions
[List any standard provisions that are absent from the document]

---

⚠️ *This risk analysis is for informational purposes only and does not constitute legal advice. Please consult a qualified attorney for specific legal guidance.*
```

**Rationale**: This format is structured enough for the AI to follow consistently, uses markdown that the existing frontend renders well, and provides both at-a-glance summary and detailed analysis.

## Research Task 5: Document Type Detection

**Question**: How should the system detect the document type to apply appropriate risk criteria?

**Decision**: Include document type detection as part of the risk analysis prompt — let the AI model identify the document type from its content and adapt criteria accordingly.

**Document types and their risk focus areas**:

| Document Type | Primary Risk Areas |
|---|---|
| Employment Contract | Termination, non-compete, compensation, benefits, IP assignment |
| Service Agreement | Liability, payment, scope, termination, indemnification |
| NDA | Scope of confidentiality, duration, carve-outs, remedies |
| Terms of Service | User rights, liability limitations, data handling, enforceability |
| Employee Handbook | Policy completeness, legal compliance, discrimination, at-will language |
| Compliance Filing | Regulatory gaps, outdated references, missing certifications |
| Commercial Lease | Rent escalation, termination, maintenance, assignment, renewal |
| Corporate Policy | Enforceability, consistency, compliance, employee protections |

**Rationale**: The AI model is well-suited to detect document types from content analysis. Encoding the risk criteria per type in the system prompt gives the model the framework to apply appropriate analysis.

## Research Task 6: Handling Pasted Text (No File Upload)

**Question**: How should risk detection work when text is pasted directly into chat?

**Decision**: The existing flow already handles this — no special changes needed.

**Rationale**:
- When a user pastes text directly into the chat (no file upload), it arrives as a regular user message.
- The routing workflow classifies it based on keywords (e.g., "what are the risks in this: [pasted text]").
- The `DocumentRiskAnalysisAgent` receives the full user message including the pasted text.
- The agent's system prompt will instruct it to analyze any legal text provided — whether from an uploaded document (injected via memory) or pasted directly in the message.
- The agent should note in its report when analyzing partial or pasted text that the analysis may be limited due to incomplete context.
