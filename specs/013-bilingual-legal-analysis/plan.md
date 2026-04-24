# Implementation Plan: Bilingual Legal Document Analysis (English + Arabic)

**Branch**: `013-bilingual-legal-analysis` | **Date**: 2026-04-20 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/013-bilingual-legal-analysis/spec.md`

## Summary

Extend the existing legal-AI assistant to analyze any legal document in English or Arabic, producing three artifacts that users can request in either language: a structured **summary**, a severity-ranked **risk report**, and **grounded Q&A** answers. For the three user-prioritized document types — investment agreement, contract, NDA — the system applies type-specific analysis templates. Documents outside those three types are still analyzed on a best-effort basis with a visible "unsupported type" banner (per Q1).

Technical approach: reuse the existing agent + orchestrator architecture (`AbstractLegalAgent`, `AgentOrchestratorService`, `SessionDocumentIngestionService`, `MemoryManager`) and add (a) a language/type detection step during ingestion, (b) a new `BilingualSummaryAgent`, (c) a bilingual variant of the existing `DocumentRiskAnalysisAgent` driven by an `outputLanguage` parameter, and (d) UI controls for output-language selection and RTL rendering. No new storage technology is introduced; Arabic/English outputs are cached per-document per-language using the existing Redis cache.

## Technical Context

**Language/Version**: Java 25 (existing project — Spring Boot 3.5.9-SNAPSHOT)
**Primary Dependencies**: Spring AI 1.1.0 (ChatModel abstraction; OpenAI GPT-4o already wired as `primaryChatModel`); Spring Web, Spring Data JPA, Spring Session Redis, Spring Cache (Redis); marked.js + highlight.js + DOMPurify for front-end markdown rendering (existing); Thymeleaf for server-rendered pages (existing)
**Storage**: PostgreSQL 16 with pgvector (existing; used for embeddings + `SessionDocument`), Redis 7 (existing; session + cache). No schema changes required beyond additive columns on `SessionDocument`.
**Testing**: JUnit 5 (existing), Spring Boot Test, Testcontainers (existing pattern) for Postgres + Redis integration tests; Mockito for service unit tests; `WebMvcTest` + `MockMultipartFile` for controller slices. Front-end: manual browser test checklist defined in quickstart (no JS test harness in repo today).
**Target Platform**: Linux server (Docker) + modern browsers (Chrome/Edge/Firefox/Safari latest). Deployment via existing `docker-compose.yml` and `k8s/` manifests.
**Project Type**: Web application (Spring Boot backend + static-asset frontend served from `src/main/resources/static/`).
**Performance Goals**: Summary generation ≤ 60s p95 (SC-001); risk report ≤ 90s p95 (SC-002); Q&A streaming first token ≤ 3s p95; classification ≤ 5s p95 for documents up to 100 pages.
**Constraints**: Must not regress existing English-only flows — all new behavior gated by `outputLanguage` param with default `en`. Must not introduce new authentication surfaces (session cookie + JWT flows unchanged). Arabic output must render RTL with correct bidirectional handling when quoting English passages. OCR confidence ≥ 0.75 threshold for reliable analysis; below that, user is warned. Per-document-per-language cached outputs evict on document deletion.
**Scale/Scope**: Supports the existing session model (1 user, N sessions, M documents per session). Benchmarks per success criteria use a curated set of ~30 documents (10 each of investment / contract / NDA, split English/Arabic). No change to concurrency profile versus feature 012.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The repository's `.specify/memory/constitution.md` is the unfilled template (all placeholders). No project-specific gates are defined. **Gate status: PASS by default.** When the constitution is later ratified, this plan should be re-evaluated against any principles it introduces (likely candidates: Test-First, Integration Testing, Observability) — all three are achievable with the approach below (JUnit + Testcontainers already present; Micrometer + Loki already wired for logs and metrics).

No complexity violations to track at this phase.

## Project Structure

### Documentation (this feature)

```text
specs/013-bilingual-legal-analysis/
├── plan.md              # This file (/speckit.plan command output)
├── spec.md              # Feature specification (input)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
│   └── openapi.yaml
├── checklists/
│   └── requirements.md  # From /speckit.specify
└── tasks.md             # Phase 2 output (/speckit.tasks — NOT created here)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── agent/
│   ├── AgentType.java                              # ADD: BILINGUAL_SUMMARY
│   ├── impl/
│   │   ├── BilingualSummaryAgent.java              # NEW — structured summary in EN/AR
│   │   └── DocumentRiskAnalysisAgent.java          # MODIFY — accept outputLanguage
│   └── AbstractLegalAgent.java                     # MODIFY — inject output-language directive in buildMessages
├── controller/
│   ├── SessionDocumentController.java              # MODIFY — new /summarize, /risks, /classify endpoints
│   └── ChatController.java                         # MODIFY — accept outputLanguage param on /stream
├── dto/
│   ├── LanguageCode.java                           # NEW — EN | AR enum
│   ├── DocumentClassification.java                 # NEW — {type, confidence, detectedLanguage}
│   ├── BilingualSummaryRequest.java                # NEW
│   ├── BilingualSummaryResponse.java               # NEW — structured summary fields
│   ├── RiskReportRequest.java                      # NEW
│   ├── RiskReportResponse.java                     # NEW — severity-grouped findings
│   └── SessionDocumentUploadResponse.java          # MODIFY — include classification result
├── model/
│   └── SessionDocument.java                        # MODIFY — add detectedLanguage, detectedType, userOverrideType, classificationConfidence, ocrConfidence
├── prompt/
│   ├── ResponseFormatInstructions.java             # MODIFY — add Arabic-language directive branch
│   ├── BilingualSummaryPrompt.java                 # NEW — system prompt + few-shots in EN/AR
│   └── LegalTerminologyGlossary.java               # NEW — curated EN↔AR legal-term glossary
├── service/
│   ├── DocumentClassificationService.java          # NEW — detects language + type at ingest
│   ├── LanguageDetectionService.java               # NEW — script-based + LLM fallback
│   ├── BilingualSummaryService.java                # NEW — orchestrates summary request, caches result
│   ├── BilingualRiskReportService.java             # NEW — wraps DocumentRiskAnalysisAgent with lang
│   └── SessionDocumentIngestionService.java        # MODIFY — call classification service; surface banner
└── workflow/
    └── RoutingWorkflow.java                        # MODIFY — language-aware routing + scope-check bypass for classified legal docs

src/main/resources/
├── application.properties                          # MODIFY — bilingual flags, glossary path, OCR threshold
├── static/
│   ├── js/chat.js                                  # MODIFY — outputLanguage selector, RTL toggle, new summary/risks buttons
│   ├── css/chat.css                                # MODIFY — RTL styles, banner styles
│   └── templates/chat.html (Thymeleaf)             # MODIFY — language toggle UI, classification banner, summary/risk panels
└── db/migration/
    └── V013__add_bilingual_document_columns.sql    # NEW — Flyway migration for new SessionDocument columns

src/test/java/com/advansys/legal_ai_assistant/
├── agent/
│   └── BilingualSummaryAgentTest.java              # NEW
├── service/
│   ├── DocumentClassificationServiceTest.java      # NEW — unit
│   ├── LanguageDetectionServiceTest.java           # NEW — unit
│   ├── BilingualSummaryServiceIntegrationTest.java # NEW — Testcontainers
│   └── BilingualRiskReportServiceIntegrationTest.java # NEW
└── controller/
    └── SessionDocumentControllerBilingualTest.java # NEW — WebMvcTest + MockMultipartFile
```

**Structure Decision**: **Web application** pattern, but using the repo's existing convention — a single Spring Boot module with static assets in `src/main/resources/static/` and Thymeleaf templates in `src/main/resources/templates/`. No new modules or subprojects. All new code lives alongside existing agents/services/controllers following established package conventions (`agent/impl`, `service`, `dto`, `prompt`).

## Complexity Tracking

> No Constitution Check violations. Table intentionally empty.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|--------------------------------------|
| (none)    | —          | —                                    |
