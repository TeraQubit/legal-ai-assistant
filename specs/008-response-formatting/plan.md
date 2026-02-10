# Implementation Plan: Well-Formatted Response Output

**Branch**: `008-response-formatting` | **Date**: 2026-02-09 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/008-response-formatting/spec.md`

## Summary

Enhance the legal AI assistant's response formatting by injecting structured prompt instructions into each agent's system prompt and the orchestrator's synthesizer prompt. **All LLM responses are raw markdown text that the frontend UI renders** — the backend streams markdown content and the chat interface is responsible for rendering it as rich formatted output (headings, tables, bold, lists, emoji, etc.). The approach uses prompt engineering as the primary mechanism (no post-processing), with a shared `ResponseFormatInstructions` utility class that provides agent-type-specific formatting directives. Each agent's system prompt is augmented with detailed markdown formatting rules including risk-level indicators, summary tables, numbered risk items, next-steps sections, and perspective-aware analysis headers.

## Technical Context

**Language/Version**: Java 25 with Spring Boot 3.5.9-SNAPSHOT
**Primary Dependencies**: Spring AI 1.1.0, Spring Boot Starter Web, OpenAI GPT-4o (via Spring AI)
**Storage**: N/A (no new storage requirements — formatting is prompt-level only)
**Testing**: JUnit 5 with Spring Boot Test, Mockito
**Target Platform**: Linux server (Docker/Kubernetes)
**Project Type**: Web application (Spring Boot backend)
**Performance Goals**: No degradation in response latency — formatting instructions add minimal token overhead (~200-400 tokens per prompt)
**Constraints**: LLM output is raw markdown streamed to the UI which renders it; no post-processing or HTML conversion on the backend
**Rendering Model**: Backend streams markdown text → Frontend UI renders markdown as rich formatted output (headings, tables, bold, lists, emoji)
**Scale/Scope**: 4 agent system prompts + 1 synthesizer prompt to update; 1 new utility class

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution is unpopulated (template only). No gates to enforce. Proceeding.

## Project Structure

### Documentation (this feature)

```text
specs/008-response-formatting/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output (N/A — no new API contracts)
└── tasks.md             # Phase 2 output (/speckit.tasks command)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── agent/
│   ├── AbstractLegalAgent.java          # Modified: buildMessages() to append formatting instructions
│   ├── LegalAgent.java                  # No change
│   ├── AgentType.java                   # No change
│   ├── AgentResponse.java              # No change
│   └── impl/
│       ├── ContractAnalysisAgent.java   # Modified: enhanced system prompt
│       ├── GeneralLegalAgent.java       # Modified: enhanced system prompt
│       ├── DocumentDraftingAgent.java   # Modified: enhanced system prompt
│       └── LegalResearchAgent.java     # Modified: enhanced system prompt
├── prompt/
│   └── ResponseFormatInstructions.java  # NEW: formatting instruction templates per agent type
└── workflow/
    └── OrchestratorWorkersWorkflow.java # Modified: enhanced SYNTHESIZER_PROMPT

src/test/java/com/advansys/legal_ai_assistant/
└── prompt/
    └── ResponseFormatInstructionsTest.java  # NEW: unit tests for formatting instructions
```

**Structure Decision**: Single project (existing Spring Boot application). New code lives in a new `prompt` package under the existing source root. No new modules, no new dependencies.

## Complexity Tracking

No constitution violations — no entries needed.
