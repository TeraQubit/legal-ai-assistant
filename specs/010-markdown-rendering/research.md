# Research: Markdown Response Rendering

**Feature**: 010-markdown-rendering
**Date**: 2026-02-11

## R-001: Current Implementation Gap Analysis

**Decision**: The existing implementation is ~85% complete. Build on it rather than rewrite.

**Rationale**: marked.js, highlight.js, and DOMPurify are already loaded and integrated. The `ChatApp` class in `chat.js` already has `renderMarkdown()`, streaming with debounce, copy buttons, and auto-scroll. Only targeted hardening is needed.

**Alternatives considered**:
- Full rewrite with React/Vue (rejected — overengineering, no build tooling in project)
- Replace marked.js with markdown-it (rejected — marked.js working fine, no benefit to switching)

## R-002: Streaming Markdown Rendering

**Decision**: Keep full re-render on each debounce tick (accumulate → parse → sanitize → inject).

**Rationale**: Markdown syntax spans multiple lines (code fences, tables, blockquotes), so incremental parsing is fragile. The 100ms debounce is sufficient to prevent performance issues. Skip highlight.js during streaming to reduce CPU cost.

**Alternatives considered**:
- Incremental/delta parsing (rejected — complex, error-prone with streaming chunks)
- Virtual scrolling for long responses (rejected — not needed for typical response lengths)

## R-003: DOMPurify Configuration

**Decision**: Use explicit allowlist configuration instead of DOMPurify defaults.

**Rationale**: Default config permits some tags unnecessary for markdown. An explicit allowlist is more secure for a legal AI tool. Allow all standard markdown-output HTML elements and `class`/`href`/`src` attributes. Block `script`, `iframe`, `object`, `embed`, `form`, `style` tags and all event handler attributes.

**Alternatives considered**:
- Backend sanitization (rejected — rendering happens client-side, sanitization must be at the injection point)
- No custom config (rejected — default is overly permissive for this use case)

## R-004: Syntax Highlighting During Streaming

**Decision**: Only apply highlight.js on `finishAssistantMessage()`, not during streaming.

**Rationale**: Syntax highlighting is CPU-intensive. Applying it on every 100ms debounce tick during streaming causes jank. Code blocks are often incomplete mid-stream. Users can read unstyled code text during streaming; highlighting is applied when the response completes.

**Alternatives considered**:
- Separate debounce for highlighting (rejected — complexity for minimal UX gain)
- Lightweight pre-highlighting (rejected — no standard lightweight alternative)
