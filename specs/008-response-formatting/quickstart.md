# Quickstart: Well-Formatted Response Output

**Feature**: 008-response-formatting
**Date**: 2026-02-09

## What This Feature Does

Enhances all AI-generated responses in the legal assistant to use well-structured markdown formatting. **The LLM outputs raw markdown text which the frontend chat UI renders** as rich formatted content (headings, tables, bold, lists, emoji). No HTML conversion or post-processing happens on the backend.

Formatting features include:
- Numbered risk items with severity indicators (🔴 High, 🟠 Medium-High, 🟡 Medium, 🟢 Low)
- Risk summary tables for at-a-glance scanning
- "Recommended Next Steps" sections with categorized action items
- Perspective-aware analysis headers (e.g., "from Party A's perspective")
- Adaptive verbosity — detailed structure for analysis, concise formatting for simple questions

## Implementation Approach

**Prompt engineering only** — no post-processing, no new middleware, no new dependencies.

1. Create `ResponseFormatInstructions` utility class with formatting directives per agent type
2. Modify `AbstractLegalAgent.buildMessages()` to inject formatting instructions as an additional SystemMessage
3. Enhance each agent's system prompt with agent-specific formatting guidance
4. Update the `OrchestratorWorkersWorkflow.SYNTHESIZER_PROMPT` with formatting rules

## Files to Change

| File | Change Type | Description |
| ---- | ----------- | ----------- |
| `src/.../prompt/ResponseFormatInstructions.java` | **NEW** | Centralized formatting instruction templates |
| `src/.../agent/AbstractLegalAgent.java` | MODIFY | Inject formatting SystemMessage in `buildMessages()` |
| `src/.../agent/impl/ContractAnalysisAgent.java` | MODIFY | Enhanced system prompt with risk analysis formatting |
| `src/.../agent/impl/GeneralLegalAgent.java` | MODIFY | Enhanced system prompt with general formatting |
| `src/.../agent/impl/DocumentDraftingAgent.java` | MODIFY | Enhanced system prompt with document formatting |
| `src/.../agent/impl/LegalResearchAgent.java` | MODIFY | Enhanced system prompt with research formatting |
| `src/.../workflow/OrchestratorWorkersWorkflow.java` | MODIFY | Enhanced synthesizer prompt |
| `src/.../prompt/ResponseFormatInstructionsTest.java` | **NEW** | Unit tests |

## How to Verify

1. Start the application
2. Upload a legal contract via the chat interface
3. Ask: "What are the risks in this document?"
4. Verify the response includes:
   - Introductory summary with analysis perspective
   - Numbered risks with severity levels and clause references
   - Risk summary table with emoji indicators
   - "Recommended Next Steps" section
   - Closing invitation for deeper analysis

## Key Design Decisions

- **Markdown output rendered by UI**: The LLM generates raw markdown text. The backend streams it via SSE (`Flux<String>`) and the frontend chat UI renders it as rich formatted output. No HTML conversion or post-processing is needed on the backend.
- **Prompt engineering over post-processing**: Streaming responses cannot be post-processed without buffering. Prompt injection guides the LLM to output well-structured markdown during generation.
- **Centralized utility class over inline prompts**: Prevents duplication and ensures formatting consistency when updating rules.
- **SystemMessage injection over prompt concatenation**: Keeps agent-specific domain expertise separate from formatting rules. Formatting instructions are added as a separate SystemMessage in `buildMessages()`.
