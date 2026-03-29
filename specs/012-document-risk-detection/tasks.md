# Tasks: Legal Document Risk Detection

**Input**: Design documents from `/specs/012-document-risk-detection/`
**Prerequisites**: plan.md (required), spec.md (required), research.md, data-model.md, contracts/

**Tests**: Not explicitly requested in the feature specification. No test tasks included.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create the new agent type and agent class that all user stories depend on

- [X] T001 Add `DOCUMENT_RISK_ANALYSIS` enum value to `src/main/java/com/advansys/legal_ai_assistant/agent/AgentType.java` — add it before `ORCHESTRATOR` with id `"document_risk_analysis"`, displayName `"Document Risk Analysis Agent"`, and description `"Specializes in detecting and reporting risks in legal documents"`.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Create the core risk analysis agent and integrate it into the routing system. All user stories depend on this.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T002 Create `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` — a new agent class extending `AbstractLegalAgent`. The `SYSTEM_PROMPT` should instruct the model to: (1) Auto-detect the document type from content (employment contract, service agreement, NDA, terms of service, employee handbook, compliance filing, commercial lease, corporate policy, or other). (2) Perform a comprehensive risk analysis covering: liability and indemnification, termination and exit provisions, payment and financial terms, intellectual property, confidentiality, compliance and regulatory, missing standard provisions, ambiguous or unclear language, unfavorable terms, and document-type-specific risk areas (see research.md for type-specific criteria table). (3) Classify each risk as High, Medium, or Low severity. (4) Reference the specific clause, section, or passage for each risk. (5) Describe the potential impact in plain language. (6) Provide an actionable recommendation for each risk. (7) Generate a risk summary table at the top with counts by severity and an overall risk assessment. (8) List any missing provisions that are standard for the document type. (9) Handle both uploaded documents (content provided via system messages from memory) and pasted text (content in the user message). (10) When analyzing pasted text, note that the analysis may be limited due to partial context. (11) Include a disclaimer: "This risk analysis is for informational purposes only and does not constitute legal advice. Please consult a qualified attorney for specific legal guidance." The agent should override `getAgentType()` to return `AgentType.DOCUMENT_RISK_ANALYSIS` and `getSystemPrompt()` to return the prompt. Constructor takes `ChatModel` and calls `super(chatModel)`.
- [X] T003 Add a `DOCUMENT_RISK_ANALYSIS` case to `getFormatInstructions()` in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` — create a new constant `DOCUMENT_RISK_FORMAT` with instructions for the structured risk report format: (1) Start with `## 📋 Document Risk Analysis` heading. (2) Show document name and auto-detected document type. (3) Risk Summary table with columns Severity and Count, using emoji indicators (🔴 High, 🟡 Medium, 🟢 Low). (4) Overall Assessment line with risk level and brief explanation. (5) Detailed Risks section with numbered risks, each having: title with severity emoji, Section/Clause reference, Description, Potential Impact, and Recommendation. (6) Missing Provisions section listing standard provisions absent from the document. (7) Disclaimer at the end. Add the case to the switch: `case DOCUMENT_RISK_ANALYSIS -> getCommonInstructions() + DOCUMENT_RISK_FORMAT + NEXT_STEPS_FORMAT;`
- [X] T004 Update `ROUTING_SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` — add a 5th agent to the routing prompt: `5. DOCUMENT_RISK_ANALYSIS - For requests to identify, detect, or assess risks in legal documents, uploaded files, or pasted legal text. Includes risk reports, risk summaries, red flag detection, and analysis of potential issues or concerns. Keywords: risk, risks, risk analysis, risk assessment, detect risks, identify risks, flag risks, red flags, potential issues, concerns, risky clauses, risk report, what are the risks`. Add routing examples: `"What are the risks in this document?" -> DOCUMENT_RISK_ANALYSIS`, `"Identify risks in this contract" -> DOCUMENT_RISK_ANALYSIS`, `"Are there any red flags?" -> DOCUMENT_RISK_ANALYSIS`. Also update the `parseAgentType` method to add a fallback: `if (cleaned.contains("RISK")) return AgentType.DOCUMENT_RISK_ANALYSIS;` before the final `return AgentType.GENERAL_LEGAL;`.
- [X] T005 Update `SCOPE_CHECK_SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` — add "document risk analysis" and "risk detection" to the BUSINESS in-scope topics list, so risk analysis requests for business/employment documents are correctly classified as in-scope.

**Checkpoint**: The risk analysis agent exists, is routable, and the scope check recognizes risk analysis as in-scope. Any user asking "What are the risks?" will be routed to the new agent.

---

## Phase 3: User Story 1 - Upload and Analyze a Document for Risks (Priority: P1) 🎯 MVP

**Goal**: Users can upload a legal document and receive a comprehensive, structured risk analysis report with severity ratings, clause references, impact descriptions, and recommendations.

**Independent Test**: Upload a sample PDF/DOCX contract and ask "What are the risks in this document?" — verify a structured risk report is returned.

### Implementation for User Story 1

- [X] T006 [US1] Refine the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` — ensure the prompt explicitly handles the uploaded document scenario: "When a user has uploaded a document, its content will be provided to you in the conversation context as system messages marked with '=== USER UPLOADED DOCUMENTS ==='. Analyze the FULL document content provided. Reference specific sections, clauses, or passages by their numbering, titles, or quoted text from the document." Add document-type-specific risk criteria sections for: employment contracts (termination, non-compete, compensation, IP assignment, at-will language), service agreements (liability caps, indemnification, scope creep, payment terms, force majeure), NDAs (scope breadth, duration, mutual vs. one-way, carve-outs, remedies), and commercial leases (rent escalation, maintenance responsibility, assignment/subletting, renewal terms, early termination).
- [X] T007 [US1] Update the welcome message in `src/main/resources/templates/chat.html` — add a "Risk Analysis" item to the capabilities list: `<li><strong>Risk Analysis</strong> — Detect risks in any business or employment document</li>`. Place it after the "Employment" and "Business" items but before "Contract Analysis".

**Checkpoint**: Users can upload a document and receive a full risk report. This is the MVP.

---

## Phase 4: User Story 2 - Risk Summary with Severity Overview (Priority: P1)

**Goal**: Every risk analysis report includes a risk summary table at the top with severity counts and an overall risk assessment.

**Independent Test**: Upload a document and verify the report starts with a summary table showing High/Medium/Low counts and an overall assessment.

### Implementation for User Story 2

- [X] T008 [US2] Enhance the `DOCUMENT_RISK_FORMAT` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` — add explicit instructions for the summary section: "The Risk Summary table MUST appear at the top of the report, immediately after the document name and type. The table MUST include: (1) A row for each severity level with emoji and count. (2) A Total row. (3) An 'Overall Assessment' line below the table that states 'High Risk', 'Medium Risk', or 'Low Risk' based on: High Risk if any High-severity risks exist, Medium Risk if Medium-severity risks exist but no High, Low Risk if only Low-severity risks. The overall assessment MUST include a one-sentence explanation and a recommendation (e.g., 'Recommend legal review before signing' for High Risk)."

**Checkpoint**: Risk reports consistently include a summary table with accurate counts and an overall assessment.

---

## Phase 5: User Story 3 - Ask Follow-Up Questions About Detected Risks (Priority: P2)

**Goal**: Users can ask follow-up questions about specific risks in the analysis, and the system provides detailed, context-aware responses referencing both the document and the risk report.

**Independent Test**: Complete a risk analysis, then ask "Tell me more about risk #1" and verify a detailed, context-aware response.

### Implementation for User Story 3

- [X] T009 [US3] Add follow-up handling instructions to the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` — append: "When a user asks a follow-up question about a previous risk analysis: (1) Reference the specific risk(s) they are asking about by number or description. (2) Provide deeper analysis including legal implications, real-world consequences, and negotiation strategies. (3) If asked for better language or alternative clauses, provide specific suggested text with explanation. (4) If asked to prioritize risks, rank them by severity and potential financial/legal impact, explaining the rationale. (5) Maintain awareness of the full document context and the complete risk analysis you previously provided."

**Checkpoint**: Follow-up questions about risks receive detailed, document-aware responses.

---

## Phase 6: User Story 4 - Analyze Risk for Different Document Types (Priority: P2)

**Goal**: The system applies type-appropriate risk criteria for different legal document types (handbooks, ToS, compliance docs, policies).

**Independent Test**: Upload an employee handbook and verify the risk analysis identifies handbook-specific risks (policy gaps, compliance issues) rather than contract-specific risks.

### Implementation for User Story 4

- [X] T010 [US4] Expand the document-type-specific risk criteria in the `SYSTEM_PROMPT` of `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` — add criteria sections for: (1) Employee Handbooks: missing required policies (anti-discrimination, harassment, safety), inconsistent at-will language, missing acknowledgment requirements, outdated legal references, gaps in leave/PTO policies, missing complaint procedures. (2) Terms of Service: overly broad liability limitations, unclear user rights, problematic data handling language, missing dispute resolution, enforceability issues (unconscionable terms), missing governing law. (3) Compliance Filings: regulatory gaps, outdated regulatory references, missing required certifications or attestations, incomplete disclosures, non-conformance with current standards. (4) Corporate Policies: enforceability concerns, inconsistency with employment law, missing enforcement mechanisms, overly vague language, conflict with other company policies.

**Checkpoint**: Different document types receive type-appropriate risk analysis. An employee handbook gets different risk criteria than a service agreement.

---

## Phase 7: User Story 5 - Risk Analysis Without File Upload (Priority: P3)

**Goal**: Users can paste legal text directly into the chat and receive a risk analysis without uploading a file.

**Independent Test**: Paste a contract clause into the chat with "What are the risks here?" and verify a risk analysis is returned.

### Implementation for User Story 5

- [X] T011 [US5] Add pasted-text handling instructions to the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` — append: "When a user pastes legal text directly in their message (without uploading a file), analyze the provided text using the same risk detection methodology. In the report header, use 'Pasted Text' as the document name. If the pasted text appears to be a partial document (a single clause, excerpt, or section), note in the summary that the analysis is based on partial text and some risks may not be detectable without the full document context. Still apply severity ratings and provide recommendations for the risks you can identify."

**Checkpoint**: Pasted legal text receives a risk analysis with appropriate caveats about partial context.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Final refinements and end-to-end verification

- [X] T012 [P] Handle edge case for non-legal documents — add instruction to the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java`: "If the provided content does not appear to be a legal document (e.g., marketing material, technical documentation, personal correspondence), respond with: 'The content provided does not appear to be a legal document. I specialize in detecting risks in legal documents such as contracts, agreements, policies, and compliance filings. Please upload a legal document for risk analysis.' Do not attempt a risk analysis on non-legal content."
- [X] T013 Verify the complete flow end-to-end by running the application (`./mvnw spring-boot:run`) and manually testing: (1) Upload a PDF contract → ask "What are the risks?" → verify structured risk report with summary table, (2) Upload a DOCX service agreement → ask "Identify risks" → verify severity ratings and clause references, (3) Upload a TXT employee handbook excerpt → verify handbook-specific risk criteria applied, (4) Ask follow-up "Tell me more about risk #1" → verify context-aware response, (5) Paste a contract clause → ask "What are the risks here?" → verify pasted text analysis with partial-context note, (6) Upload a non-legal document → verify polite rejection, (7) Ask "Review this contract" (without risk keywords) → verify it routes to ContractAnalysisAgent (existing behavior preserved), (8) Ask an out-of-scope question → verify scope filter still works. Document results in quickstart.md.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Phase 1 (T001) — BLOCKS all user stories
- **User Story 1 (Phase 3)**: Depends on Phase 2 completion
- **User Story 2 (Phase 4)**: Depends on Phase 2 completion — can run in parallel with US1
- **User Story 3 (Phase 5)**: Depends on Phase 2 completion — benefits from US1 for testing
- **User Story 4 (Phase 6)**: Depends on Phase 2 completion — can run in parallel with US1
- **User Story 5 (Phase 7)**: Depends on Phase 2 completion — can run in parallel with US1
- **Polish (Phase 8)**: Depends on all user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Depends on Foundational only. Modifies DocumentRiskAnalysisAgent.java and chat.html.
- **User Story 2 (P1)**: Depends on Foundational only. Modifies ResponseFormatInstructions.java. Can run in parallel with US1 (different file).
- **User Story 3 (P2)**: Depends on Foundational only. Modifies DocumentRiskAnalysisAgent.java. Best done after US1 (same file).
- **User Story 4 (P2)**: Depends on Foundational only. Modifies DocumentRiskAnalysisAgent.java. Best done after US3 (same file, additive).
- **User Story 5 (P3)**: Depends on Foundational only. Modifies DocumentRiskAnalysisAgent.java. Best done after US4 (same file, additive).

### Within Each User Story

- Prompt changes are the primary implementation unit
- Each story's changes are additive to the agent's system prompt
- Story complete before moving to next priority

### Parallel Opportunities

- **US1 and US2** can be implemented in parallel (different files: DocumentRiskAnalysisAgent.java vs ResponseFormatInstructions.java)
- **T012 and T013** in Polish phase: T012 can run in parallel with verification prep
- US3, US4, US5 all modify the same file (DocumentRiskAnalysisAgent.java) so they should be sequential

---

## Parallel Example: Phase 2 (Foundational)

```bash
# T003 and T004+T005 can be done in parallel (different files):
Task T003: "Add format instructions in ResponseFormatInstructions.java"
Task T004: "Update routing prompt in RoutingWorkflow.java"
Task T005: "Update scope check in RoutingWorkflow.java" (same file as T004, do sequentially with T004)
```

---

## Implementation Strategy

### MVP First (User Story 1 + 2)

1. Complete Phase 1: Setup (T001) — add enum value
2. Complete Phase 2: Foundational (T002-T005) — agent, format, routing
3. Complete Phase 3: User Story 1 (T006-T007) — refined prompt + welcome message
4. Complete Phase 4: User Story 2 (T008) — summary format enhancement
5. **STOP and VALIDATE**: Upload a document, verify risk report with summary table
6. Deploy/demo if ready — this is a working MVP

### Incremental Delivery

1. Setup + Foundational → Risk analysis agent exists and is routable
2. Add US1 + US2 → Upload documents, get risk reports with summaries → Deploy/Demo (MVP!)
3. Add US3 → Follow-up questions work → Deploy/Demo
4. Add US4 → Multiple document types handled → Deploy/Demo
5. Add US5 → Pasted text works → Deploy/Demo
6. Polish → Edge cases, verification

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- No test tasks included (not explicitly requested in spec)
- No database migrations needed — agent + routing + prompt changes only
- Total: 13 tasks across 8 phases
- Key insight: Most user story tasks are additive modifications to the same system prompt in DocumentRiskAnalysisAgent.java — the prompt grows incrementally with each story
- The existing document upload → extraction → memory injection pipeline requires ZERO changes
- Commit after each task or logical group
