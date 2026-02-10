# Research: Well-Formatted Response Output

**Feature**: 008-response-formatting
**Date**: 2026-02-09

## Research Questions & Findings

### R1: Prompt Engineering vs. Post-Processing for Response Formatting

**Decision**: Prompt engineering (system prompt injection)

**Rationale**:
- **The LLM output is raw markdown text that the frontend UI renders** as rich formatted content. The backend does not convert markdown to HTML — it streams the raw markdown via SSE and the chat interface renders it directly. This means the LLM must generate well-structured markdown natively.
- The system uses streaming responses (`Flux<String>`) via SSE. Post-processing a streaming response to enforce formatting structure would require buffering the entire response, defeating the purpose of streaming and degrading perceived latency.
- Modern LLMs (GPT-4o, which this project uses) reliably follow detailed formatting instructions when provided in system prompts. The formatting quality from well-crafted prompt instructions is high enough to not require a validation/repair step.
- Prompt engineering is the least invasive approach — it requires no new middleware, no response interceptors, and no changes to the streaming pipeline.
- The existing agents already have formatting hints in their system prompts (e.g., ContractAnalysisAgent: "Format your analysis with clear sections and a summary of key findings"). These just need to be made more specific and consistent.

**Alternatives considered**:
1. **Post-processing with ResponseFormatter service**: Would require buffering streamed output, parsing markdown structure, and re-emitting. Adds latency and complexity. Rejected.
2. **Hybrid approach (prompt + validation)**: Adding a validation step after streaming completes to log formatting compliance. Could be useful for monitoring but not for enforcement during streaming. Deferred to future improvement.
3. **Structured output (JSON schema enforcement)**: Spring AI supports structured output with BeanOutputConverter. However, this produces JSON, not formatted markdown text. The chat interface expects rendered markdown, not structured data. Not applicable for this use case.

### R2: Where to Place Formatting Instructions

**Decision**: Create a centralized `ResponseFormatInstructions` utility class in a new `prompt` package. Each agent's `getSystemPrompt()` method appends agent-type-specific formatting instructions from this class.

**Rationale**:
- Centralizing formatting instructions in one class ensures consistency across all agents.
- Agent-type-specific variations (e.g., ContractAnalysisAgent needs risk tables, DocumentDraftingAgent needs document structure) are handled through method overloading by `AgentType`.
- The `AbstractLegalAgent.buildMessages()` method provides a single injection point — formatting instructions are appended as an additional SystemMessage after the agent-specific prompt.
- This avoids bloating each agent's inline `SYSTEM_PROMPT` constant with formatting rules.

**Alternatives considered**:
1. **Inline in each agent's SYSTEM_PROMPT**: Simple but leads to copy-paste duplication and makes updates error-prone. Rejected.
2. **External template files (classpath resources)**: Over-engineered for prompt text strings. Adds file I/O and resource loading complexity. Rejected.
3. **Application properties/YAML configuration**: Not well-suited for multi-line prompt text with markdown examples. Rejected.

### R3: Handling the Synthesizer Prompt (OrchestratorWorkersWorkflow)

**Decision**: Enhance the existing `SYNTHESIZER_PROMPT` constant with formatting directives that match the agent formatting style.

**Rationale**:
- The synthesizer already combines multi-agent results into a single response. Its prompt currently says "Organize the content logically with clear sections" but lacks specifics.
- Adding the same formatting conventions (risk tables, next-steps sections, perspective headers) ensures complex multi-agent responses are formatted identically to single-agent responses.
- The synthesizer prompt uses `String.formatted()` for dynamic content. Formatting instructions can be added as static prefix text.

### R4: Risk Level Visual Indicators in Markdown

**Decision**: Use emoji-based indicators combined with text labels: `🔴 High`, `🟠 Medium-High`, `🟡 Medium`, `🟢 Low`.

**Rationale**:
- The user's example explicitly uses `🔴` and `🟠` in the risk summary table.
- Emoji indicators are universally supported in modern markdown renderers and chat interfaces.
- They provide immediate visual scanning capability without requiring custom CSS or HTML.
- Combined with text labels, they remain accessible for screen readers and text-only clients.

**Alternatives considered**:
1. **Text-only labels (HIGH, MEDIUM, LOW)**: Functional but lacks visual impact. The user's example specifically uses emoji. Rejected.
2. **HTML badge/color spans**: Not reliably supported across all markdown renderers. Rejected.
3. **Unicode block characters (█ ▓ ░)**: Less universally rendered. Rejected.

### R5: Perspective-Aware Analysis Implementation

**Decision**: Include perspective instructions in the ContractAnalysisAgent's formatting prompt. The LLM identifies parties from the document context and states the analysis perspective in the introductory summary. Perspective switching is handled via conversation context (the user asks "show me from X's perspective" and the agent responds accordingly).

**Rationale**:
- No new data model or state is needed. The LLM can identify parties from uploaded document context (already provided via MemoryManager).
- Perspective switching is a natural language instruction that the LLM handles well when conversation history is preserved.
- The existing memory system (short-term + episodic) maintains context for follow-up perspective-switch requests.

### R6: Adaptive Verbosity

**Decision**: Include verbosity guidelines in the formatting instructions that differentiate between "analytical responses" (risk analysis, contract review, comparison) and "informational responses" (general questions, term definitions).

**Rationale**:
- Analytical responses warrant full structured formatting (headings, tables, numbered risks, next steps).
- Simple informational responses should use lighter formatting (bold key terms, brief bullet points) to avoid over-formatting short answers.
- The LLM can distinguish between these response types based on the query nature — no classification logic needed in code.
