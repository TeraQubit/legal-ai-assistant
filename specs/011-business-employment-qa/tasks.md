# Tasks: Business & Employment General Q&A

**Input**: Design documents from `/specs/011-business-employment-qa/`
**Prerequisites**: plan.md (required), spec.md (required), research.md, data-model.md, contracts/

**Tests**: Not explicitly requested in the feature specification. No test tasks included.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create the foundational data structures needed for scope classification

- [X] T001 Create `ScopeResult` record with fields `inScope` (boolean), `category` (String: "BUSINESS", "EMPLOYMENT", "OUT_OF_SCOPE"), and `topicHint` (String) in `src/main/java/com/advansys/legal_ai_assistant/workflow/ScopeResult.java`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Implement the centralized scope-check mechanism in the routing layer and integrate it into the orchestrator. All user stories depend on this.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T002 Add `checkScope(String userInput)` method to `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` — this method uses the existing `ChatModel` to classify the user's query as BUSINESS, EMPLOYMENT, or OUT_OF_SCOPE. Use a system prompt that lists the in-scope topics (employment: termination, wages, discrimination, harassment, workplace safety, leave policies, employee rights, non-competes, unemployment, worker classification; business: LLCs, corporations, partnerships, contracts, IP basics, trademarks, compliance, licensing, commercial leases, business disputes, business tax) and explicitly lists out-of-scope topics (family law, criminal law, immigration, landlord-tenant residential, personal injury, estate planning, bankruptcy personal). Return a `ScopeResult` record. Parse the AI response to extract the category and topic hint.
- [X] T003 Modify `streamRequest()` in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java` — after saving the user message to memory (existing step), call `routingWorkflow.checkScope(userInput)`. If `!scopeResult.inScope()`, return a `Flux.just(...)` containing the polite decline message: "I appreciate your question, but it falls outside my current area of focus. I specialize in **business** and **employment** legal topics.\n\nFor questions about [topicHint], I'd recommend consulting a specialized attorney or legal professional who can provide guidance.\n\nIf you have any questions about business formation, contracts, workplace rights, or employment law, I'm here to help!" — also save this decline as an AssistantMessage to chatMemory so conversation history is preserved. Skip the existing routing and agent invocation for out-of-scope queries.
- [X] T004 Modify `processRequestInternal()` in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java` — add the same scope check as T003 before the `isComplexQuery` check. If out-of-scope, return `AgentResponse.success(declineMessage, AgentType.GENERAL_LEGAL, Map.of("scopeFiltered", "true"))` without invoking any agent.

**Checkpoint**: Scope filtering infrastructure is ready — out-of-scope queries are now blocked at the orchestrator level before any agent is invoked.

---

## Phase 3: User Story 1 - Ask a General Employment Question (Priority: P1) 🎯 MVP

**Goal**: Users can ask employment-related questions and receive helpful, general legal information responses with appropriate disclaimers.

**Independent Test**: Submit employment questions (termination, wages, discrimination) via the chat interface and verify relevant, informative responses scoped to employment law.

### Implementation for User Story 1

- [X] T005 [US1] Update the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/GeneralLegalAgent.java` — replace the current broad "Areas of general guidance" list (which includes civil rights, consumer protection, family law, criminal justice, immigration, etc.) with a focused list covering only employment and business topics. Employment topics: termination and wrongful dismissal, wages/overtime/compensation, workplace discrimination and harassment, employee rights and protections, leave policies (sick leave, family leave, FMLA), workplace safety (OSHA), non-compete and NDA agreements in employment context, unemployment benefits, worker classification (employee vs. contractor). Business topics: business formation (LLC, corporation, partnership, sole proprietorship), contracts and agreements, intellectual property basics (trademarks, copyrights, patents), business compliance and licensing, small business regulations, commercial leases, business disputes and resolution, general business tax concepts. Add an explicit instruction: "If a user asks about topics outside business and employment (such as family law, criminal law, immigration, landlord-tenant, personal injury, estate planning), politely explain that you specialize in business and employment topics only and recommend consulting a specialized professional." Keep the existing formatting instructions, disclaimer section, and attorney-referral guidelines.
- [X] T006 [US1] Update the welcome message in `src/main/resources/templates/chat.html` — replace the current `<div class="message-body">` content (lines 53-62) with: `<p>Hello! I'm your AI Legal Assistant. I can help with general legal information related to <strong>business</strong> and <strong>employment</strong> topics.</p><p>What can I help you with?</p><ul><li><strong>Employment</strong> — Termination, wages, discrimination, workplace rights</li><li><strong>Business</strong> — LLCs, contracts, trademarks, compliance</li><li><strong>Contract Analysis</strong> — Review business and employment agreements</li><li><strong>Document Drafting</strong> — Create business and employment documents</li></ul><p><em>Note: I provide general information, not legal advice. Laws vary by jurisdiction.</em></p>`

**Checkpoint**: Employment questions are answered correctly. Welcome message shows narrowed scope. This is the MVP.

---

## Phase 4: User Story 2 - Ask a General Business Question (Priority: P1)

**Goal**: Users can ask business-related questions and receive helpful, general legal information responses.

**Independent Test**: Submit business questions (LLC formation, contracts, trademarks) via the chat interface and verify relevant, informative responses scoped to business law.

### Implementation for User Story 2

- [X] T007 [US2] Update the `ROUTING_SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` — modify the GENERAL_LEGAL agent description to specify "For general questions about business and employment law topics" instead of the current generic "For general legal questions, explanations of legal concepts, rights inquiries, process questions." Update the keywords to include business and employment-specific terms: "business formation, LLC, corporation, employment, termination, wages, discrimination, workplace, rights, contract basics, trademark, compliance." Add a note in the prompt: "If the query is about a topic outside business and employment (e.g., family law, criminal law, immigration), still route to GENERAL_LEGAL — the agent will handle the scope decline."
- [X] T008 [P] [US2] Add scope constraint to the system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/LegalResearchAgent.java` — add a paragraph to the existing system prompt: "SCOPE RESTRICTION: You are limited to researching business and employment law topics only. If a user requests research on topics outside this scope (family law, criminal law, immigration, etc.), politely explain that you specialize in business and employment legal research and recommend consulting a specialized professional."
- [X] T009 [P] [US2] Add scope constraint to the system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentDraftingAgent.java` — add a paragraph to the existing system prompt: "SCOPE RESTRICTION: You are limited to drafting business and employment-related documents only (e.g., employment contracts, NDAs, business agreements, corporate documents, compliance notices). If a user requests drafting of documents outside this scope (family law documents, criminal defense filings, immigration forms, etc.), politely explain that you specialize in business and employment document drafting and recommend consulting a specialized professional."

**Checkpoint**: Business questions are answered correctly. All agents (research, drafting) are scope-constrained. Routing prompt reflects narrowed focus.

---

## Phase 5: User Story 3 - Out-of-Scope Question Handling (Priority: P2)

**Goal**: Users who ask questions outside business and employment domains receive a polite, helpful decline message that explains the system's focus and suggests consulting appropriate professionals.

**Independent Test**: Submit out-of-scope questions (family law, criminal law, immigration, non-legal topics) and verify the system returns a scope-limitation message without attempting to answer.

### Implementation for User Story 3

- [X] T010 [US3] Refine the decline message template in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java` — extract the hardcoded decline message from T003/T004 into a private helper method `buildDeclineMessage(ScopeResult scopeResult)` that dynamically inserts the detected topic hint. If `topicHint` is empty or generic, use a fallback message without mentioning a specific topic. Ensure the decline message uses markdown formatting consistent with other agent responses (bold for emphasis, line breaks between paragraphs).
- [X] T011 [US3] Update `checkScope()` in `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` — enhance the scope classification prompt to also detect non-legal questions (e.g., "What's the weather?", "Tell me a joke") and classify them as OUT_OF_SCOPE with a topicHint of "non-legal topic". This ensures the system handles both out-of-scope legal topics and completely non-legal questions gracefully.

**Checkpoint**: Out-of-scope questions (family law, criminal, immigration, non-legal) all receive clear decline messages. No leakage of out-of-scope answers through any agent route.

---

## Phase 6: User Story 4 - Follow-Up Questions in Context (Priority: P3)

**Goal**: Users can ask follow-up questions on business or employment topics, and the system maintains conversational context to provide coherent, context-aware responses.

**Independent Test**: Submit an initial business or employment question, then ask a contextual follow-up, and verify the response builds on the previous exchange.

### Implementation for User Story 4

- [X] T012 [US4] Update scope check in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java` to be context-aware — when `checkScope()` classifies a query as OUT_OF_SCOPE, check conversation history first. If the previous messages in the session were about an in-scope topic, and the current query could be a follow-up (e.g., "What about taxes for that?", "How long do I have?"), treat it as in-scope and route normally. This prevents false-positive scope rejections for contextual follow-ups that lack explicit business/employment keywords. Implementation: before returning the decline for out-of-scope, check if the last N messages (e.g., 3) in chatMemory for this session were in-scope; if so, skip the scope filter and proceed with normal routing.
- [X] T013 [US4] Add context-awareness instruction to the `SYSTEM_PROMPT` in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/GeneralLegalAgent.java` — add to the "Your approach" section: "6. When responding to follow-up questions, reference relevant information from the conversation to provide coherent, connected answers. If a follow-up is ambiguous, relate it to the most recent business or employment topic discussed."

**Checkpoint**: Follow-up questions on employment and business topics receive context-aware responses. Ambiguous follow-ups are handled gracefully.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final refinements that affect multiple user stories

- [X] T014 [P] Update `ContractAnalysisAgent` system prompt in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/ContractAnalysisAgent.java` — add a note that contract analysis is available for business and employment-related agreements. No need to restrict this agent heavily since contracts are inherently in-scope for business, but mention the system's focus area in the prompt for consistency.
- [X] T015 Verify the complete flow end-to-end by running the application (`./mvnw spring-boot:run`) and manually testing: (1) employment question → informative response, (2) business question → informative response, (3) family law question → decline message, (4) criminal law question → decline message, (5) non-legal question → decline message, (6) follow-up question → context-aware response, (7) contract analysis request → works for business contracts, (8) document drafting request → works for employment documents. Document results in quickstart.md.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Phase 1 (T001) — BLOCKS all user stories
- **User Story 1 (Phase 3)**: Depends on Phase 2 completion
- **User Story 2 (Phase 4)**: Depends on Phase 2 completion — can run in parallel with US1
- **User Story 3 (Phase 5)**: Depends on Phase 2 completion — can run in parallel with US1/US2
- **User Story 4 (Phase 6)**: Depends on Phase 2 completion — benefits from US1 being done first for testing
- **Polish (Phase 7)**: Depends on all user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Depends on Foundational only. Modifies GeneralLegalAgent.java and chat.html.
- **User Story 2 (P1)**: Depends on Foundational only. Modifies RoutingWorkflow.java, LegalResearchAgent.java, DocumentDraftingAgent.java. Can run in parallel with US1 (different files).
- **User Story 3 (P2)**: Depends on Foundational only. Refines AgentOrchestratorService.java and RoutingWorkflow.java. Best done after US1/US2 so decline messages can be tested against working in-scope responses.
- **User Story 4 (P3)**: Depends on Foundational only. Modifies AgentOrchestratorService.java and GeneralLegalAgent.java. Best done after US1 for realistic testing.

### Within Each User Story

- Prompt changes before routing changes
- Core implementation before refinements
- Story complete before moving to next priority

### Parallel Opportunities

- **US1 and US2** can be implemented in parallel (different files: GeneralLegalAgent vs RoutingWorkflow/LegalResearchAgent/DocumentDraftingAgent)
- **T008 and T009** within US2 can run in parallel (different agent files)
- **T014** in Polish phase can run in parallel with T015

---

## Parallel Example: User Story 2

```bash
# These two tasks modify different files and can run in parallel:
Task T008: "Add scope constraint to LegalResearchAgent.java"
Task T009: "Add scope constraint to DocumentDraftingAgent.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001) — create ScopeResult record
2. Complete Phase 2: Foundational (T002-T004) — scope check + orchestrator integration
3. Complete Phase 3: User Story 1 (T005-T006) — narrowed prompt + welcome message
4. **STOP and VALIDATE**: Test employment questions get correct answers, out-of-scope questions get declined
5. Deploy/demo if ready — this is a working MVP

### Incremental Delivery

1. Setup + Foundational → Scope filtering active
2. Add US1 → Employment Q&A works → Deploy/Demo (MVP!)
3. Add US2 → Business Q&A + all agents scope-constrained → Deploy/Demo
4. Add US3 → Polished decline messages → Deploy/Demo
5. Add US4 → Follow-up context awareness → Deploy/Demo
6. Polish → Final verification

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- No test tasks included (not explicitly requested in spec)
- No database migrations needed — this is entirely prompt + code logic
- Total: 15 tasks across 7 phases
- Key risk: AI classification accuracy for edge cases — monitor checkScope() results in logs
- Commit after each task or logical group
