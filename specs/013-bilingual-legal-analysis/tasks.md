---
description: "Task list for feature 013-bilingual-legal-analysis"
---

# Tasks: Bilingual Legal Document Analysis (English + Arabic)

**Input**: Design documents from `/specs/013-bilingual-legal-analysis/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/openapi.yaml
**Tests**: Not explicitly requested in the spec — test tasks are NOT auto-generated. When the team wants TDD coverage, add test tasks at the top of each story phase following the naming convention `T0xx [P] [USx] <...>Test.java`.

**Organization**: Tasks are grouped by user story so each P1/P2/P3 slice can be implemented, tested, and delivered independently. User Story 1 is the MVP.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no in-progress dependencies)
- **[USx]**: Which user story this task belongs to
- Exact file paths are included in every task

## Path Conventions

This is a Spring Boot web application. All paths are absolute from the repo root:

- Java source: `src/main/java/com/advansys/legal_ai_assistant/...`
- Java tests: `src/test/java/com/advansys/legal_ai_assistant/...`
- Resources: `src/main/resources/...` (properties, static assets, templates, Flyway migrations)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Introduce the language primitive, migrate the schema, and register the new agent type — the small set of changes every subsequent phase depends on.

- [X] T001 Add `LanguageCode` enum (values `EN`, `AR`, display name, locale tag) in `src/main/java/com/advansys/legal_ai_assistant/dto/LanguageCode.java`
- [X] T002 [P] Add `BILINGUAL_SUMMARY` entry to `src/main/java/com/advansys/legal_ai_assistant/agent/AgentType.java`
- [X] T003 Create Flyway migration `src/main/resources/db/migration/V013__add_bilingual_document_columns.sql` adding columns `detected_language`, `detected_type`, `user_override_type`, `classification_confidence`, `ocr_confidence` to `session_documents` + index on `detected_type`
- [X] T004 [P] Add bilingual feature flags and tuning keys (`bilingual.enabled`, `bilingual.default-output-language`, `bilingual.ocr-confidence-threshold=0.75`, `bilingual.classification.llm-fallback-threshold=0.6`) in `src/main/resources/application.properties`

**Checkpoint**: Enum + migration + config are in place. Phase 2 can begin.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Ship the cross-cutting primitives every user story depends on — extended `SessionDocument` model, bilingual-aware agent plumbing, glossary, UI language toggle.

**⚠️ CRITICAL**: No user story phase can begin until this phase is complete.

- [X] T005 Extend JPA entity `src/main/java/com/advansys/legal_ai_assistant/model/SessionDocument.java` with new fields (`detectedLanguage`, `detectedType`, `userOverrideType`, `classificationConfidence`, `ocrConfidence`) + `effectiveType()` derived accessor; update `@Column` mappings to match V013 migration
- [X] T006 [P] Add `DocumentClassification` DTO (detectedLanguage, detectedType, confidence, userOverridable, banner) in `src/main/java/com/advansys/legal_ai_assistant/dto/DocumentClassification.java`
- [X] T007 [P] Add `DocumentType` enum (INVESTMENT, CONTRACT, NDA, OTHER) in `src/main/java/com/advansys/legal_ai_assistant/dto/DocumentType.java`
- [X] T008 [P] Create `LegalTerminologyGlossary` holding the curated ~50-term EN↔AR map plus formatter that emits it as a SystemMessage in `src/main/java/com/advansys/legal_ai_assistant/prompt/LegalTerminologyGlossary.java`
- [X] T009 Extend `src/main/java/com/advansys/legal_ai_assistant/prompt/ResponseFormatInstructions.java` with an `outputLanguage` branch that appends an Arabic/English language directive and glossary reference to the format instructions
- [X] T010 Modify `src/main/java/com/advansys/legal_ai_assistant/agent/AbstractLegalAgent.java`: overload `process(...)` and `processStream(...)` to accept an optional `LanguageCode outputLanguage`; `buildMessages` prepends a language directive + glossary SystemMessage when provided; existing no-lang callers keep current behavior (defaults to `EN`)
- [X] T011 Extend `src/main/java/com/advansys/legal_ai_assistant/dto/SessionDocumentUploadResponse.java` with optional `classification: DocumentClassification` and `ocrConfidence` fields; update `success(...)` factory accordingly
- [X] T012 [P] Add RTL + language-toggle styles to `src/main/resources/static/css/chat.css` (`.rtl`, `.rtl .message-body`, `.banner-unsupported-type`, `bdi` passthrough rules)
- [X] T013 [P] Add bilingual toggle + persistent `outputLanguage` state (localStorage key `outputLanguage`) to `src/main/resources/static/js/chat.js` — applies/removes `.rtl` class on the chat root and on newly rendered message bubbles

**Checkpoint**: Schema + entity + agent plumbing + UI shell all ready. User-story phases can now proceed in parallel.

---

## Phase 3: User Story 1 — Bilingual Document Summarization (Priority: P1) 🎯 MVP

**Goal**: A user uploads a legal document and requests a structured summary in their chosen output language (English or Arabic); the response includes parties, dates, obligations, monetary amounts, governing law, termination conditions, and is cached per `{documentId, outputLanguage}`.

**Independent Test**: From quickstart.md §4, upload `sample-nda-en.pdf`, call `POST /api/session/documents/{id}/summary?outputLanguage=AR` and verify the response contains Arabic-script text in `markdown`, numeric fields identical to the English variant (SC-010), a non-empty `disclaimer`, and a party list matching the source.

### Implementation for User Story 1

- [X] T014 [P] [US1] Add `Party`, `MonetaryAmount`, `NotableClause` value DTOs in `src/main/java/com/advansys/legal_ai_assistant/dto/` (one file per record)
- [X] T015 [P] [US1] Add `BilingualSummaryResponse` DTO (full shape from `data-model.md §3`) in `src/main/java/com/advansys/legal_ai_assistant/dto/BilingualSummaryResponse.java`
- [X] T016 [US1] Create `BilingualSummaryPrompt` with EN + AR system prompt branches, glossary injection, and four few-shot examples (EN-doc→EN, AR-doc→AR, EN-doc→AR, AR-doc→EN) in `src/main/java/com/advansys/legal_ai_assistant/prompt/BilingualSummaryPrompt.java`
- [X] T017 [US1] Implement `BilingualSummaryAgent` extending `AbstractLegalAgent` — `getAgentType()==BILINGUAL_SUMMARY`, `getSystemPrompt()` delegates to `BilingualSummaryPrompt.forLanguage(outputLanguage)` — in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/BilingualSummaryAgent.java`
- [X] T018 [US1] Implement `BilingualSummaryService` that (1) loads the `SessionDocument`, (2) invokes `BilingualSummaryAgent` with a `BeanOutputConverter<BilingualSummaryResponse>`-driven prompt, (3) renders the localized Markdown view, (4) caches the response in Redis under key `summary:{documentId}:{outputLanguage}` in `src/main/java/com/advansys/legal_ai_assistant/service/BilingualSummaryService.java`
- [X] T019 [US1] Add `@PostMapping("/{documentId}/summary")` handler to `src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java` taking `outputLanguage` query param (default `EN`), returning `ResponseEntity<BilingualSummaryResponse>`; 409 when document state is not `READY`, 404 when missing
- [X] T020 [US1] Register cache invalidation for summary artifacts on document deletion in `src/main/java/com/advansys/legal_ai_assistant/cache/CacheInvalidationService.java` (add `invalidateSummaryCaches(documentId)` pattern `summary:{documentId}:*`)
- [X] T021 [US1] Front-end — add a **Summary** action button next to each uploaded document pill in `src/main/resources/static/js/chat.js`; on click, POST with current `outputLanguage`, render the returned `markdown` into a new summary message bubble with classification banner when present
- [X] T022 [US1] Front-end — render the banner (when `bannerMessage` present) using the `.banner-unsupported-type` style defined in T012; in `src/main/resources/static/js/chat.js`

**Checkpoint**: US1 is end-to-end usable. The MVP can be demoed: upload → English summary → Arabic summary (cached) → cross-language numeric parity.

---

## Phase 4: User Story 2 — Bilingual Risk Detection (Priority: P1)

**Goal**: A user uploads a document and receives a severity-grouped risk report in either language with verbatim source citations (English quotes stay English even when the answer is Arabic, wrapped in `<bdi>`).

**Independent Test**: From quickstart.md §5, upload an NDA with an uncapped indemnity, call `POST /api/session/documents/{id}/risks?outputLanguage=EN` and verify a HIGH-severity finding with a `quotedSourcePassage` matching the source text; repeat with `outputLanguage=AR` and verify `severity`, `category`, and `quotedSourcePassage` are identical while `title`/`explanation`/`mitigation` are Arabic.

### Implementation for User Story 2

- [X] T023 [P] [US2] Add `Severity` (HIGH/MEDIUM/LOW) and `OverallAssessment` (HIGH_RISK/MEDIUM_RISK/LOW_RISK) enums in `src/main/java/com/advansys/legal_ai_assistant/dto/Severity.java` and `src/main/java/com/advansys/legal_ai_assistant/dto/OverallAssessment.java`
- [X] T024 [P] [US2] Add `RiskFinding` and `RiskReportResponse` DTOs (shape from `data-model.md §4`) in `src/main/java/com/advansys/legal_ai_assistant/dto/RiskFinding.java` and `src/main/java/com/advansys/legal_ai_assistant/dto/RiskReportResponse.java`
- [X] T025 [US2] Extend the existing `src/main/java/com/advansys/legal_ai_assistant/agent/impl/DocumentRiskAnalysisAgent.java` system prompt with explicit EN/AR branches, type-specific templates for INVESTMENT/CONTRACT/NDA/OTHER (reuse existing sections, add INVESTMENT), `<bdi>` handling rule for cross-language quotes, and structured-output schema directive
- [X] T026 [US2] Implement `BilingualRiskReportService` — loads `SessionDocument`, selects the type-specific template by `effectiveType()`, invokes `DocumentRiskAnalysisAgent` through `BeanOutputConverter<RiskReportResponse>`, derives `overallAssessment` per rule, renders localized Markdown, caches under key `risks:{documentId}:{outputLanguage}:{effectiveType}` in `src/main/java/com/advansys/legal_ai_assistant/service/BilingualRiskReportService.java`
- [X] T027 [US2] Add `@PostMapping("/{documentId}/risks")` handler to `src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java` taking `outputLanguage` query param, returning `ResponseEntity<RiskReportResponse>`; same 404/409 semantics as T019
- [X] T028 [US2] Extend `src/main/java/com/advansys/legal_ai_assistant/cache/CacheInvalidationService.java` with `invalidateRiskCaches(documentId)` (pattern `risks:{documentId}:*`); ensure deletion and classification-override paths call it
- [X] T029 [US2] Front-end — add a **Risks** action button on document pills in `src/main/resources/static/js/chat.js`; render response `markdown` with severity badges wired to existing admin CSS classes; respect current RTL toggle

**Checkpoint**: US2 is end-to-end usable. Users now have summary AND risk report in both languages.

---

## Phase 5: User Story 3 — Bilingual Q&A with Citations (Priority: P2)

**Goal**: A user asks natural-language questions about an uploaded document in English or Arabic and receives grounded answers in their chosen output language with verifiable citations; when the document does not contain the answer, the system declines rather than fabricating.

**Independent Test**: From quickstart.md §8, upload an English NDA, ask "متى تنتهي اتفاقية عدم الإفشاء؟" with `outputLanguage=EN`; verify the streamed answer is English, names the duration, and cites a clause. Then ask a question whose answer is not in the document and verify the system states so without fabricating.

### Implementation for User Story 3

- [X] T030 [US3] Add `outputLanguage` query param to the streaming chat endpoint in `src/main/java/com/advansys/legal_ai_assistant/controller/ChatController.java`; default `EN`; thread the value into the orchestrator call
- [X] T031 [US3] Overload `streamRequest(...)` and `processRequest(...)` in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java` to accept `LanguageCode outputLanguage`; pass it into `agent.processStream(...)` via the Phase-2 T010 overloads
- [X] T032 [US3] Extend `src/main/java/com/advansys/legal_ai_assistant/workflow/RoutingWorkflow.java` scope check with Arabic keyword equivalents for business/employment terms; emit the scope-decline message in the caller's `outputLanguage`
- [X] T033 [P] [US3] Add `QAMetadata` DTO (questionLanguage, answerLanguage, citedPassages, confidence, declinedReason) in `src/main/java/com/advansys/legal_ai_assistant/dto/QAMetadata.java`; wire it into the assistant-message metadata persisted by `AgentOrchestratorService` into chat memory
- [X] T034 [US3] Add a post-processing step in `AgentOrchestratorService` that, for Arabic answers containing English source quotes, wraps those quotes in `<bdi>...</bdi>` so the browser bidi algorithm preserves them (markdown passthrough); implement in `src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java`
- [X] T035 [US3] Update the generic Q&A prompt (system directive appended in `src/main/java/com/advansys/legal_ai_assistant/agent/impl/GeneralLegalAgent.java`) to require explicit "information not present in the document" refusal when grounding fails — supporting FR-012 / SC-008
- [X] T036 [US3] Front-end — thread the current `outputLanguage` through every chat `fetch('/api/chat/stream')` call in `src/main/resources/static/js/chat.js`; ensure the language toggle change does NOT retroactively re-render past messages but applies to new ones

**Checkpoint**: US3 is end-to-end usable. Users can ask cross-language questions with citations and get principled refusals for unanswerable questions.

---

## Phase 6: User Story 4 — Automatic Language + Type Detection (Priority: P3)

**Goal**: On upload the system auto-detects the document's language and classifies its type (INVESTMENT/CONTRACT/NDA/OTHER) with confidence, shows both to the user on the document pill, and lets the user override the classification.

**Independent Test**: From quickstart.md §7, upload `sample-employment-en.pdf`; verify `classification.detectedType == OTHER` with a non-empty `banner`. PATCH `/api/session/documents/{id}/classification` to set `CONTRACT`; re-run summary and confirm the banner is no longer present and the template is contract-specific.

### Implementation for User Story 4

- [X] T037 [P] [US4] Implement `LanguageDetectionService` — script-ratio heuristic primary, LLM fallback for mixed-script documents per `research.md R1` — in `src/main/java/com/advansys/legal_ai_assistant/service/LanguageDetectionService.java`
- [X] T038 [P] [US4] Implement `DocumentClassificationService` — keyword rules pass (EN+AR term lists) then LLM zero-shot via structured output per `research.md R2` — in `src/main/java/com/advansys/legal_ai_assistant/service/DocumentClassificationService.java`
- [X] T039 [US4] Hook classification into ingestion — after parsing but before chunking — inside `src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentIngestionService.java`: persist `detectedLanguage`, `detectedType`, `classificationConfidence`, `ocrConfidence`; surface `DocumentClassification` + OCR warning in the upload response (uses T011)
- [X] T040 [US4] Add `@PatchMapping("/{documentId}/classification")` handler to `src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java` that writes `userOverrideType`, invalidates risk + summary caches (T020, T028), and returns the updated `DocumentClassification`
- [X] T041 [US4] Surface OCR-confidence warnings (<0.75) in the upload response message and log-at-WARN in `src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentIngestionService.java`
- [X] T042 [US4] Front-end — render the classification pill (language badge + type label + confidence + optional banner) on every uploaded document in `src/main/resources/static/js/chat.js`; add the "Change type" dropdown that calls the PATCH endpoint

**Checkpoint**: All four user stories are independently functional. Feature is complete end-to-end.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Documentation, observability, and the final walkthrough.

- [X] T043 [P] Update `README.md` and `DEVELOPMENT.md` with the new bilingual endpoints + language toggle UX; mention `outputLanguage` query param convention
- [X] T044 [P] Emit Micrometer counters for the new operations in `src/main/java/com/advansys/legal_ai_assistant/metrics/QueryMetricsService.java`: `bilingual_summary_requests_total{language}`, `bilingual_risk_requests_total{language}`, `document_classification_total{type,language}` so Grafana panels can track SC-001, SC-002, SC-006
- [X] T045 Run the full manual validation in `specs/013-bilingual-legal-analysis/quickstart.md` steps 1–10 against a local `docker compose up -d` stack; record observed summary/risk latencies and confirm SC-001 (summary ≤ 60s p95) and SC-002 (risk ≤ 90s p95)
- [X] T046 Verify cache-eviction paths by uploading, generating summary + risk in both languages, deleting the document, and asserting `summary:*` and `risks:*` keys are absent from Redis (spot-check via `docker exec legal-ai-redis redis-cli KEYS "summary:*"`)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: No dependencies — can start immediately.
- **Phase 2 (Foundational)**: Depends on Phase 1 completion — **blocks all user stories**.
- **Phase 3 (US1) + Phase 4 (US2) + Phase 5 (US3) + Phase 6 (US4)**: Each depends only on Phase 2. They can proceed in parallel (separate developers) or sequentially in priority order.
- **Phase 7 (Polish)**: Depends on the user stories being implemented (at least US1 for the README update; all four for T045).

### Within-Story Task Ordering

- Within each user story phase, DTOs (T015/T024/T033) can run in parallel with other DTOs but MUST precede the services that consume them.
- The service task (T018, T026) MUST precede the controller task (T019, T027) that wires it.
- Front-end tasks (T021/T022, T029, T036, T042) are independent of the backend-build order and can start as soon as their contract is stable, but functional testing requires the backend endpoint to be live.

### User Story Independence

- **US1 (summary)** depends on Phase 2 only. When US4 is not yet implemented, US1 treats documents as `OTHER` type unless the user explicitly sets a type via an ad-hoc admin path — SC-003 still holds for documents where the user manually specifies the type.
- **US2 (risk)** depends on Phase 2 only. Same fallback as US1: without US4, `effectiveType()==OTHER` drives the generic template.
- **US3 (Q&A)** depends on Phase 2 only and does not require US1/US2 (grounds on the raw document via existing RAG).
- **US4 (auto-detect)** is independent of US1/US2/US3 but **enhances** their quality by providing a real `effectiveType()` for template selection. Cache keys in US1/US2 naturally invalidate on type change (T040 hooks T020 + T028).

### Parallel Opportunities

- Phase 1: **T001, T002, T004** parallel; T003 (migration) stands alone.
- Phase 2: **T006, T007, T008, T012, T013** can run in parallel; T005 + T010 + T011 are the single-entity touches; T009 touches `ResponseFormatInstructions.java`; T010 touches `AbstractLegalAgent.java` — both are single-file.
- Phase 3: **T014 + T015** in parallel (both are new DTO files).
- Phase 4: **T023 + T024** in parallel.
- Phase 6: **T037 + T038** in parallel (different files).
- Phase 7: **T043 + T044** in parallel (docs vs. metrics).

### Multi-Developer Strategy

Once Phase 2 lands, a three-developer split works cleanly:
- Dev A takes US1 (Phase 3) — the MVP.
- Dev B takes US2 (Phase 4) — close follow-up.
- Dev C takes US3 (Phase 5) — landed alongside.
US4 (Phase 6) can be picked up by whichever developer finishes first; it is purely additive and does not block releases of US1/US2/US3.

---

## Implementation Strategy

### MVP First (US1 only)

1. Complete **Phase 1** (Setup) — ~½ day.
2. Complete **Phase 2** (Foundational) — ~1–2 days; blocks the rest.
3. Complete **Phase 3** (US1 summarization) — ~2 days.
4. **Stop and validate** — walk through quickstart.md §1–§5 in Arabic + English. Numeric parity (SC-010) is the primary acceptance gate.
5. Deploy/demo — users can already summarize NDAs/contracts/investment agreements in both languages. Useful as-is.

### Incremental Delivery

1. Phase 1 + Phase 2 → foundation.
2. + Phase 3 (US1) → MVP, summaries in both languages.
3. + Phase 4 (US2) → risk reports in both languages.
4. + Phase 5 (US3) → bilingual Q&A with citations.
5. + Phase 6 (US4) → automatic classification quality uplift.
6. + Phase 7 (Polish) → metrics dashboards, docs, quickstart sign-off.

Each increment adds user value without regressing the previous increments.

---

## Notes

- `[P]` tasks = different files, no in-flight dependencies.
- Every task lists an exact file path so an implementer can open the file and get to work.
- Tests are not pre-listed (not explicitly requested in the spec). When adding TDD: put contract tests (WebMvcTest for each new endpoint) at the top of each user-story phase, and put integration tests (Testcontainers + real Postgres + Redis) after services.
- Commit after each task or logical group. The branch is `013-bilingual-legal-analysis`.
- Any task in Phase 2 failing validation blocks every user-story phase — inspect before proceeding.
