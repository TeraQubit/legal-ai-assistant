# Implementation Plan: Legal Document Risk Detection

**Branch**: `012-document-risk-detection` | **Date**: 2026-03-29 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/012-document-risk-detection/spec.md`

## Summary

Enable the Legal AI Assistant to detect and report risks in any uploaded legal document — not just contracts. This extends the existing ContractAnalysisAgent's risk detection approach into a dedicated **Document Risk Analysis** capability accessible through the normal chat flow. The implementation primarily involves creating a new `DocumentRiskAnalysisAgent` with a comprehensive risk-detection system prompt, updating the routing workflow to detect risk analysis requests (especially when documents are uploaded), and ensuring the existing document memory injection pipeline feeds full document content to the agent. The risk report follows a structured format: individual risks with severity, clause references, impact, and recommendations, plus a summary table.

## Technical Context

**Language/Version**: Java 25 with Spring Boot 3.5.9
**Primary Dependencies**: Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Spring AI Tika Document Reader, Thymeleaf
**Storage**: PostgreSQL 16 with pgvector (existing, no changes); in-memory SessionDocumentStore for uploaded documents
**Testing**: JUnit 5, Spring Boot Test, Mockito
**Target Platform**: Linux server (web application)
**Project Type**: Web application (Spring Boot backend + Thymeleaf/JS frontend)
**Performance Goals**: Risk analysis complete within 30 seconds for documents up to 20 pages
**Constraints**: Must work within existing document upload pipeline (PDF, DOCX, TXT, max 25MB); must leverage existing memory injection system; must not break existing contract analysis or other agent flows
**Scale/Scope**: Existing multi-user web app scale maintained

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution is a template with no concrete gates defined. No violations to check. **PASS**.

## Project Structure

### Documentation (this feature)

```text
specs/012-document-risk-detection/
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
│   ├── AgentType.java                              # MODIFY: Add DOCUMENT_RISK_ANALYSIS enum value
│   └── impl/
│       └── DocumentRiskAnalysisAgent.java           # NEW: Dedicated risk detection agent
├── workflow/
│   └── RoutingWorkflow.java                         # MODIFY: Add risk analysis routing + document-aware detection
├── prompt/
│   └── ResponseFormatInstructions.java              # MODIFY: Add risk report format instructions for new agent type
└── ...

src/main/resources/
├── templates/
│   └── chat.html                                    # MODIFY: Update welcome message to include risk analysis capability
└── ...

src/test/java/com/advansys/legal_ai_assistant/
├── agent/impl/
│   └── DocumentRiskAnalysisAgentTest.java           # NEW: Test risk detection agent
└── workflow/
    └── RoutingWorkflowTest.java                     # MODIFY: Test risk analysis routing
```

**Structure Decision**: Existing web application structure. One new agent class is added; routing and format instructions are updated in existing files. No new modules or directories needed.

## Complexity Tracking

> No constitution violations to justify. The feature adds a new specialized agent (following the existing agent pattern) and routing updates — no new infrastructure or architectural changes.
