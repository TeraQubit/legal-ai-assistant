# Implementation Plan: Business & Employment General Q&A

**Branch**: `011-business-employment-qa` | **Date**: 2026-03-29 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/011-business-employment-qa/spec.md`

## Summary

Narrow the Legal AI Assistant's scope to handle only **business** and **employment** general questions. This involves modifying the system prompts in GeneralLegalAgent to restrict topic coverage, adding a scope-filtering layer in RoutingWorkflow to detect and reject out-of-scope queries before they reach any agent, and updating the frontend welcome message to reflect the narrowed focus. The approach leverages prompt engineering and a lightweight topic classification step — no new agents, services, or database changes are needed.

## Technical Context

**Language/Version**: Java 25 with Spring Boot 3.5.9
**Primary Dependencies**: Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Thymeleaf
**Storage**: PostgreSQL 16 with pgvector (existing, no changes needed)
**Testing**: JUnit 5, Spring Boot Test, Mockito
**Target Platform**: Linux server (web application)
**Project Type**: Web application (Spring Boot backend + Thymeleaf/JS frontend)
**Performance Goals**: Responses within 5 seconds (existing target maintained)
**Constraints**: No new dependencies; prompt-level changes only for topic scope; must not break existing contract analysis, document drafting, or legal research agent flows
**Scale/Scope**: Single-user to multi-user web app (existing scale maintained)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution is a template with no concrete gates defined. No violations to check. **PASS**.

## Project Structure

### Documentation (this feature)

```text
specs/011-business-employment-qa/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
└── tasks.md             # Phase 2 output (via /speckit.tasks)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── agent/
│   └── impl/
│       └── GeneralLegalAgent.java       # MODIFY: Narrow system prompt to business + employment
├── workflow/
│   └── RoutingWorkflow.java             # MODIFY: Add scope filtering for out-of-scope rejection
├── service/
│   └── AgentOrchestratorService.java    # MODIFY: Handle scope-rejected queries (return polite decline)
└── ...

src/main/resources/
├── templates/
│   └── chat.html                        # MODIFY: Update welcome message
└── static/js/
    └── chat.js                          # No changes needed (dynamic rendering)

src/test/java/com/advansys/legal_ai_assistant/
├── agent/impl/
│   └── GeneralLegalAgentTest.java       # NEW: Test narrowed prompt behavior
├── workflow/
│   └── RoutingWorkflowTest.java         # NEW/MODIFY: Test scope filtering
└── service/
    └── AgentOrchestratorServiceTest.java # NEW/MODIFY: Test out-of-scope handling
```

**Structure Decision**: Existing web application structure. No new modules or directories needed — this feature modifies existing files and adds corresponding tests.

## Complexity Tracking

> No constitution violations to justify. This feature is intentionally simple — it's a scope constraint applied through prompt engineering and a routing filter, not a new capability.
