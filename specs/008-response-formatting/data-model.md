# Data Model: Well-Formatted Response Output

**Feature**: 008-response-formatting
**Date**: 2026-02-09

## Overview

This feature does not introduce new persistent entities or database changes. The "data model" consists of the prompt instruction structures used to guide LLM response formatting. These are compile-time constants, not runtime data.

## Entities

### ResponseFormatInstructions (Utility Class)

A static utility class providing formatting instruction text constants organized by agent type and response category.

**Fields / Constants**:

| Name | Type | Description |
| ---- | ---- | ----------- |
| `COMMON_FORMAT_RULES` | `String` | Base markdown formatting rules shared across all agents (headings, lists, bold, tables) |
| `RISK_ANALYSIS_FORMAT` | `String` | Formatting template for risk analysis responses: numbered risks with severity, clause refs, impact, summary table |
| `NEXT_STEPS_FORMAT` | `String` | Formatting template for the "Recommended Next Steps" section with contextual categorization |
| `PERSPECTIVE_FORMAT` | `String` | Formatting template for perspective-aware analysis headers and party identification |
| `VERBOSITY_RULES` | `String` | Guidelines for adaptive verbosity based on query complexity |
| `SYNTHESIZER_FORMAT` | `String` | Formatting rules specific to the multi-agent synthesizer prompt |

**Methods**:

| Method | Returns | Description |
| ------ | ------- | ----------- |
| `getFormatInstructions(AgentType)` | `String` | Returns the complete formatting instruction block for a given agent type |
| `getCommonInstructions()` | `String` | Returns formatting rules common to all agents |
| `getSynthesizerInstructions()` | `String` | Returns formatting rules for the orchestrator synthesizer |

### Agent Type → Format Mapping

| Agent Type | Format Sections Applied |
| ---------- | ---------------------- |
| `CONTRACT_ANALYSIS` | COMMON + RISK_ANALYSIS + NEXT_STEPS + PERSPECTIVE + VERBOSITY |
| `LEGAL_RESEARCH` | COMMON + NEXT_STEPS + VERBOSITY |
| `DOCUMENT_DRAFTING` | COMMON (document-specific structure preserved) |
| `GENERAL_LEGAL` | COMMON + VERBOSITY |

## Relationships

```
AgentType (enum) ──uses──▶ ResponseFormatInstructions (utility)
                              │
                              ├── COMMON_FORMAT_RULES
                              ├── RISK_ANALYSIS_FORMAT
                              ├── NEXT_STEPS_FORMAT
                              ├── PERSPECTIVE_FORMAT
                              └── VERBOSITY_RULES

AbstractLegalAgent ──calls──▶ ResponseFormatInstructions.getFormatInstructions(agentType)
                              │
                              └── Appends result as additional SystemMessage in buildMessages()

OrchestratorWorkersWorkflow ──calls──▶ ResponseFormatInstructions.getSynthesizerInstructions()
                                       │
                                       └── Appends result to SYNTHESIZER_PROMPT
```

## Validation Rules

- Format instruction strings must not exceed 1000 tokens to avoid excessive prompt overhead
- All format instructions must use standard markdown syntax only (no HTML, no custom tags)
- Risk level indicators must use the defined emoji set: 🔴 🟠 🟡 🟢
- Format instructions must not contain implementation-specific details (no Java, no API endpoints)

## State Transitions

N/A — no stateful entities. All formatting instructions are compile-time constants.
