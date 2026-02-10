```markdown
# Tasks: Well-Formatted Response Output

**Input**: Design documents from `/specs/008-response-formatting/`
**Prerequisites**: plan.md (required), spec.md (required), research.md, data-model.md, quickstart.md

**Tests**: Unit tests included — explicitly part of the implementation plan.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing. The rendering model is: **LLM generates raw markdown → backend streams via SSE → frontend chat UI renders as rich formatted output**. All formatting is achieved through prompt engineering only — no post-processing or HTML conversion on the backend.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3, US4)
- Include exact file paths in descriptions

## Path Conventions

- **Source**: `src/main/java/com/advansys/legal_ai_assistant/`
- **Tests**: `src/test/java/com/advansys/legal_ai_assistant/`

---

## Phase 1: Setup

**Purpose**: Create the centralized formatting instruction utility class that all agents will use to guide the LLM's markdown output for frontend rendering

- [X] T001 Create `ResponseFormatInstructions` utility class in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with `COMMON_FORMAT_RULES` constant defining base markdown formatting directives (headings hierarchy, numbered lists, bullet points, bold emphasis, table usage) that instruct the LLM to produce well-structured markdown for the frontend UI to render
- [X] T002 Add `VERBOSITY_RULES` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with adaptive verbosity guidelines — detailed structured markdown for analytical responses (risk analysis, contract review), concise formatting for simple informational responses (term definitions, yes/no questions)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Wire the formatting injection point in the base agent class so all agents automatically include markdown formatting directives in their LLM system prompts — ensuring every streamed response contains well-structured markdown for the UI to render

**⚠️ CRITICAL**: No user story work can begin until this phase is complete — all agents depend on the base class injection mechanism

- [X] T003 Modify `AbstractLegalAgent.buildMessages()` in `src/main/java/com/advansys/legal_ai_assistant/agent/AbstractLegalAgent.java` to inject an additional `SystemMessage` containing agent-type-specific formatting instructions (via `ResponseFormatInstructions.getFormatInstructions(getAgentType())`) after the agent's domain system prompt — this ensures every agent's LLM call includes markdown formatting directives so the streamed response is well-structured for UI rendering
- [X] T004 Add `getCommonInstructions()` and `getFormatInstructions(AgentType)` methods to `ResponseFormatInstructions.java` — `getFormatInstructions` returns combined formatting instruction blocks per agent type using a switch expression on `AgentType`, `getCommonInstructions` returns `COMMON_FORMAT_RULES` + `VERBOSITY_RULES`

**Checkpoint**: Foundation ready — the LLM receives formatting directives for every agent interaction, producing markdown that the frontend UI renders as rich formatted output. User story-specific formatting constants can now be added independently.

---

## Phase 3: User Story 1 — Structured Risk Analysis Response (Priority: P1) 🎯 MVP

**Goal**: When a user uploads a legal document and asks about risks, the LLM generates well-structured markdown containing numbered risk items with severity indicators (🔴🟠🟡🟢), clause references, impact assessments, and a summary table — the frontend chat UI renders this markdown as a visually scannable risk analysis

**Independent Test**: Upload any legal contract → ask "What are the risks in this document?" → verify the streamed markdown response renders in the UI with introductory summary, numbered risks with severity levels, clause references, and a risk summary table

### Implementation for User Story 1

- [X] T005 [P] [US1] Add `RISK_ANALYSIS_FORMAT` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with detailed risk analysis markdown structure: introductory summary with scope, numbered risk items each containing title, severity indicator (🔴 High / 🟠 Medium-High / 🟡 Medium / 🟢 Low), clause reference, explanation, and impact — plus a summary table template that the UI renders for at-a-glance scanning
- [X] T006 [US1] Update the `getFormatInstructions(AgentType)` switch expression in `ResponseFormatInstructions.java` to return `COMMON + RISK_ANALYSIS_FORMAT` for `AgentType.CONTRACT_ANALYSIS` so the contract analysis agent's LLM calls include risk-specific markdown directives for UI rendering
- [X] T007 [US1] Enhance `ContractAnalysisAgent` system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/ContractAnalysisAgent.java` to reinforce risk-analysis-specific formatting guidance (structured risk format, severity indicators, summary table expectations) within the agent's domain expertise prompt — complementing the injected formatting SystemMessage

**Checkpoint**: User Story 1 is functional — contract risk analysis queries produce structured markdown that the UI renders with risk levels, clause references, and summary tables

---

## Phase 4: User Story 2 — Actionable Next Steps and Recommendations (Priority: P2)

**Goal**: Every document analysis response concludes with a clearly formatted "Recommended Next Steps" markdown section containing categorized action items (e.g., pre-signature vs. post-signature) and a closing invitation for deeper analysis — the frontend UI renders this as a visually distinct recommendations block

**Independent Test**: Request any document analysis → verify the response ends with a clearly separated "Recommended Next Steps" section that the UI renders as categorized, actionable bullet points with a closing invitation

### Implementation for User Story 2

- [X] T008 [P] [US2] Add `NEXT_STEPS_FORMAT` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with the markdown template for the "Recommended Next Steps" section — contextual categorization (e.g., "If already signed" vs. "If not yet signed"), bulleted actionable items, and closing invitation for deeper analysis — all structured markdown that the UI renders as a clear action block
- [X] T009 [US2] Update the `getFormatInstructions(AgentType)` switch expression in `ResponseFormatInstructions.java` to include `NEXT_STEPS_FORMAT` for `AgentType.CONTRACT_ANALYSIS` and `AgentType.LEGAL_RESEARCH` — both agents should instruct the LLM to produce next-steps markdown when analyzing documents
- [X] T010 [US2] Enhance `LegalResearchAgent` system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/LegalResearchAgent.java` to instruct the LLM to conclude research responses with next steps and a user invitation — also override `buildMessages()` to inject formatting instructions (this agent has custom RAG context injection that bypasses the base class `buildMessages()`)

**Checkpoint**: User Stories 1 AND 2 are functional — risk analysis includes next steps, and legal research responses also end with recommendations, all rendered by the UI

---

## Phase 5: User Story 3 — Consistent Formatting Across All Response Types (Priority: P3)

**Goal**: All AI-generated responses follow consistent markdown formatting conventions regardless of query type — headings, lists, bold emphasis, tables where applicable — so the frontend UI renders a uniform, professional experience across risk analysis, clause explanation, contract comparison, and general questions

**Independent Test**: Ask three different types of questions (risk analysis, clause explanation, general question) → verify all responses follow consistent markdown formatting conventions that the UI renders with proper structure appropriate to complexity

### Implementation for User Story 3

- [X] T011 [P] [US3] Enhance `GeneralLegalAgent` system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/GeneralLegalAgent.java` to include markdown formatting guidance — proper headings, lists, bold for key terms, tables where comparative data is presented — ensuring the LLM produces markdown that the UI renders consistently with other agent responses
- [X] T012 [P] [US3] Enhance `DocumentDraftingAgent` system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentDraftingAgent.java` to include formatting guidance for both document drafting and document discussion modes — maintaining the same markdown conventions (headings, structured sections) that the UI renders uniformly
- [X] T013 [US3] Add `SYNTHESIZER_FORMAT` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with formatting rules for the multi-agent synthesizer — ensuring combined multi-agent responses produce the same markdown structure as single-agent responses when rendered by the UI
- [X] T014 [US3] Add `getSynthesizerInstructions()` method to `ResponseFormatInstructions.java` and update `OrchestratorWorkersWorkflow` in `src/main/java/com/advansys/legal_ai_assistant/workflow/OrchestratorWorkersWorkflow.java` to append synthesizer formatting instructions to the `SYNTHESIZER_PROMPT` — ensuring orchestrated multi-agent responses produce consistent markdown output for UI rendering

**Checkpoint**: All response types produce consistently formatted markdown — the UI renders a uniform experience regardless of which agent or workflow handles the query

---

## Phase 6: User Story 4 — Perspective-Aware Responses (Priority: P4)

**Goal**: When analyzing a multi-party legal document, the LLM's markdown output explicitly states the analysis perspective (e.g., "from Advansys ESC's perspective") and supports switching perspectives on follow-up requests — the UI renders the perspective header as a clear section heading that frames the entire analysis

**Independent Test**: Upload a two-party agreement → request analysis → verify the markdown response states which party's perspective is used (rendered by UI as a clear header) → ask for the other party's perspective → verify the response adjusts framing accordingly

### Implementation for User Story 4

- [X] T015 [P] [US4] Add `PERSPECTIVE_FORMAT` constant in `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with markdown template for perspective-aware analysis — party identification header, perspective statement in introductory summary, instruction to adjust risk/recommendation framing based on the identified party — all producing markdown that the UI renders with a prominent perspective indicator
- [X] T016 [US4] Update the `getFormatInstructions(AgentType)` switch expression in `ResponseFormatInstructions.java` to include `PERSPECTIVE_FORMAT` for `AgentType.CONTRACT_ANALYSIS` — the contract analysis agent produces the full suite of formatting directives: common rules + risk analysis + next steps + perspective, all generating structured markdown for the UI to render

**Checkpoint**: Contract analysis responses identify parties and state the analysis perspective — the UI renders perspective headers prominently as part of the structured markdown output

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Unit tests, end-to-end validation, and consistency review

- [X] T017 [P] Create `ResponseFormatInstructionsTest` in `src/test/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructionsTest.java` with unit tests: verify `getFormatInstructions()` returns correct content per `AgentType`, verify `getSynthesizerInstructions()` includes synthesizer formatting, verify `getCommonInstructions()` includes base markdown rules, verify all `AgentType` values are handled without exceptions, verify token overhead stays within budget (~200-400 tokens per agent, ~2000 max for CONTRACT_ANALYSIS which includes all format sections)
- [X] T018 [P] Validate implementation against `specs/008-response-formatting/quickstart.md` — start the application, upload a legal contract, ask "What are the risks in this document?", verify the streamed markdown renders in the frontend UI with: introductory summary with perspective, numbered risks with severity indicators, risk summary table, "Recommended Next Steps" section, closing invitation for deeper analysis
- [X] T019 Review all modified agent prompts for consistency — ensure `ContractAnalysisAgent`, `LegalResearchAgent`, `GeneralLegalAgent`, `DocumentDraftingAgent`, and `OrchestratorWorkersWorkflow` all instruct the LLM to produce markdown that follows the same conventions and renders uniformly in the frontend chat UI

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — create the utility class and constants
- **Foundational (Phase 2)**: Depends on Phase 1 — wires the injection mechanism in `AbstractLegalAgent`
- **User Stories (Phases 3–6)**: All depend on Phase 2 completion
  - US1 (risk analysis) → US2 (next steps) → US3 (consistency) → US4 (perspective) in priority order
  - US1 and US2 can proceed in parallel (different constants, different agents)
  - US3 and US4 can proceed in parallel after US1/US2 (different files)
- **Polish (Phase 7)**: Depends on all user stories being complete

### User Story Dependencies

- **US1 (P1)**: Can start after Phase 2 — no dependencies on other stories
- **US2 (P2)**: Can start after Phase 2 — independent of US1 (different format constant, partially overlaps on switch expression)
- **US3 (P3)**: Can start after Phase 2 — enhances agents not touched by US1/US2
- **US4 (P4)**: Can start after Phase 2 — adds perspective constant and updates CONTRACT_ANALYSIS switch (light dependency on US1 switch entry)

### Within Each User Story

- Constants/templates before switch expression updates
- Switch expression updates before agent prompt enhancements
- Agent prompt enhancements before checkpoint validation

### Parallel Opportunities

- T001 and T002 (Phase 1): Both modify the same file but different constants — run sequentially
- T005 and T008 (US1/US2 format constants): Different constants in the same file — can be authored in parallel
- T007 and T010 (agent prompt enhancements): Different agent files — fully parallel
- T011 and T012 (US3 agents): Different agent files — fully parallel
- T015 (US4 constant): Independent of US3 tasks — can run in parallel with Phase 5
- T017 and T018 (Phase 7): Test writing and manual validation — fully parallel

---

## Parallel Example: User Stories 1 & 2

```text
# After Phase 2 completes, launch US1 and US2 constants in parallel:
Task T005: "Add RISK_ANALYSIS_FORMAT constant in ResponseFormatInstructions.java"
Task T008: "Add NEXT_STEPS_FORMAT constant in ResponseFormatInstructions.java"

# Then agent enhancements in parallel (different files):
Task T007: "Enhance ContractAnalysisAgent system prompt"
Task T010: "Enhance LegalResearchAgent system prompt"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001–T002) — create ResponseFormatInstructions with base markdown rules
2. Complete Phase 2: Foundational (T003–T004) — wire formatting injection in AbstractLegalAgent
3. Complete Phase 3: User Story 1 (T005–T007) — risk analysis produces structured markdown for UI rendering
4. **STOP and VALIDATE**: Upload a contract, ask about risks, verify the UI renders structured risk analysis with severity indicators and summary table
5. Deploy/demo the MVP

### Incremental Delivery

1. Setup + Foundational → All agents receive base markdown formatting directives, UI renders better-structured output
2. Add US1 → Risk analysis with severity indicators, summary tables → Deploy (MVP!)
3. Add US2 → Next steps and recommendations appended to analyses → Deploy
4. Add US3 → All agents produce consistent markdown across response types → Deploy
5. Add US4 → Perspective-aware analysis for multi-party documents → Deploy
6. Each story adds formatting capability without breaking previous stories — the UI renders all improvements incrementally

### Parallel Team Strategy

With multiple developers after Phase 2:

- Developer A: US1 (risk analysis format) + US4 (perspective format) — both for CONTRACT_ANALYSIS agent
- Developer B: US2 (next steps format) + US3 (general/drafting consistency) — cross-agent formatting
- Stories integrate cleanly — all write to ResponseFormatInstructions.java constants and separate agent files

---

## Notes

- **Rendering model**: LLM generates raw markdown → backend streams via SSE (`Flux<String>`) → frontend chat UI renders as rich formatted output (headings, tables, bold, lists, emoji indicators). No HTML conversion or post-processing on the backend.
- All formatting achieved through prompt engineering only — SystemMessage injection in `buildMessages()` + agent-specific prompt enhancements
- Token overhead budget: ~200-400 tokens per agent, ~2000 max for CONTRACT_ANALYSIS (which gets all format sections)
- `LegalResearchAgent` overrides `buildMessages()` for RAG context injection — formatting injection must be added in its override, not just the base class
- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
```
