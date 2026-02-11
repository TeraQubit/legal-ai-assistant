# Implementation Plan: Markdown Response Rendering

**Branch**: `010-markdown-rendering` | **Date**: 2026-02-11 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/010-markdown-rendering/spec.md`

## Summary

Render AI responses as rich, formatted markdown in the frontend chat interface. The project already has a working foundation — marked.js (v11.1.1), highlight.js (v11.9.0), and DOMPurify (v3.2.4) are already loaded, and `chat.js` has a `renderMarkdown()` method with streaming support. This plan focuses on hardening, completing, and polishing the existing implementation rather than building from scratch.

## Technical Context

**Language/Version**: JavaScript (ES2020+, browser-native) — no build step
**Primary Dependencies**: marked.js 11.1.1 (CDN), highlight.js 11.9.0 (CDN), DOMPurify 3.2.4 (CDN)
**Storage**: N/A (localStorage for conversation history — existing)
**Testing**: Manual browser testing + optional unit tests with a test HTML page
**Target Platform**: Modern browsers (Chrome, Firefox, Safari, Edge — latest 2 major versions)
**Project Type**: Web application (Spring Boot backend, vanilla JS frontend)
**Performance Goals**: Render chunks within 100ms debounce window; no jank on 10,000-word responses
**Constraints**: No build tooling (vanilla JS, CDN dependencies); must work with SSE streaming
**Scale/Scope**: Single-page chat interface; one user session at a time

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The constitution file is a blank template (no project-specific principles defined). No gate violations to evaluate. Proceeding.

## Project Structure

### Documentation (this feature)

```text
specs/010-markdown-rendering/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output (minimal — no new data entities)
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output (no new API contracts — frontend-only)
└── tasks.md             # Phase 2 output (/speckit.tasks command)
```

### Source Code (repository root)

```text
src/main/resources/
├── templates/
│   └── chat.html              # Thymeleaf template — CDN script tags (existing)
└── static/
    ├── js/
    │   └── chat.js            # ChatApp class — rendering logic (existing, modify)
    └── css/
        └── chat.css           # Message body styling (existing, modify)
```

**Structure Decision**: This is a frontend-only feature modifying 3 existing files (`chat.html`, `chat.js`, `chat.css`). No new files are needed. The existing Spring Boot + Thymeleaf architecture is preserved.

## Complexity Tracking

No constitution violations to justify.

---

## Phase 0: Research

### R-001: Current Implementation Gap Analysis

**Decision**: The existing implementation is ~85% complete. The following gaps need to be addressed:

**What already works:**
- marked.js configured with GFM and line breaks enabled
- DOMPurify sanitization applied before `innerHTML` injection
- Progressive streaming with 100ms debounce via `renderState`
- Code block syntax highlighting with `hljs.highlightElement()`
- Code block copy buttons (added in `addCodeCopyButtons()`)
- Full message copy button (rich-text + plain-text clipboard via `ClipboardItem`)
- Smart auto-scroll (`shouldAutoScroll()` with 100px threshold)
- Comprehensive CSS for headings, lists, tables, blockquotes, code blocks

**Gaps to fill:**
1. **Syntax highlighting during streaming**: `hljs.highlightElement()` is only called in `finishAssistantMessage()`, not during progressive rendering. Code blocks appear unstyled while streaming.
2. **DOMPurify configuration**: Using default config — should explicitly allow specific tags/attributes needed for markdown rendering and block dangerous ones.
3. **Malformed markdown handling**: No explicit fallback if `marked.parse()` partially fails on incomplete streaming content (e.g., unclosed code fences mid-stream).
4. **Long response performance**: No virtualization or lazy rendering for very long responses. The full HTML is re-rendered on every debounce tick during streaming.
5. **Missing `lang-*` class pass-through**: highlight.js needs the language class on `<code>` elements; need to confirm marked.js outputs it.

**Rationale**: Building on the existing foundation minimizes risk and avoids rewriting working code.

**Alternatives considered**:
- Full rewrite with a reactive framework (rejected — overengineering for single-page chat)
- Using markdown-it instead of marked.js (rejected — marked.js already integrated and working)

### R-002: Streaming Markdown Rendering Best Practices

**Decision**: Keep the current approach (accumulate text → re-render full markdown on debounce) with targeted optimizations.

**Rationale**:
- Re-rendering the full accumulated text on each debounce tick is simple and correct for markdown, because markdown syntax can span multiple lines (e.g., code fences, tables).
- Incremental/partial markdown parsing is complex and error-prone.
- The 100ms debounce already prevents excessive renders.
- For performance on long responses, we can skip highlight.js during streaming and only apply it on finish.

**Alternatives considered**:
- Incremental markdown parsing (rejected — complex, fragile with streaming chunks)
- Virtual scrolling (rejected — overkill for typical chat response lengths)

### R-003: DOMPurify Configuration

**Decision**: Configure DOMPurify with an explicit allowlist appropriate for markdown rendering.

**Rationale**: The default DOMPurify config is permissive. For a legal AI assistant, we should:
- Allow: standard HTML from markdown (p, h1-h6, ul, ol, li, table, thead, tbody, tr, th, td, blockquote, pre, code, em, strong, a, hr, br, img, span, div, del, sup, sub)
- Allow attributes: href, src, alt, title, class (for syntax highlighting), id
- Block: script, iframe, object, embed, form, input, style (tag), event handlers
- Configure: `ADD_ATTR: ['target']` for links to open in new tab

**Alternatives considered**: Sanitize on the backend instead (rejected — rendering is client-side, sanitization should be at the injection point)

### R-004: Highlight.js During Streaming

**Decision**: Do NOT apply highlight.js during streaming; only apply on `finishAssistantMessage()`.

**Rationale**:
- Syntax highlighting is CPU-intensive and code blocks are often incomplete during streaming.
- Applying highlighting on every debounce tick causes jank.
- Users can see the code text fine without coloring — highlighting is a polish step.
- The current implementation already does this correctly.

**Alternatives considered**: Debounce highlighting separately (rejected — adds complexity for minimal UX gain)

---

## Phase 1: Design

### Data Model

No new data entities. The feature operates on:
- **Accumulated text** (`renderState.accumulatedText`): Raw markdown string from SSE chunks — existing.
- **Raw markdown** (`messageBody.dataset.raw`): Stored on the DOM element for copy functionality — existing.
- **Conversation history** (localStorage): Stores raw markdown per message — existing.

No changes to the backend, database, or API contracts.

### API Contracts

No new API endpoints. The feature consumes the existing:
- `POST /api/chat/stream` — SSE stream of text chunks (existing, no changes)

### Component Design

#### 1. Markdown Rendering Pipeline (modify `chat.js`)

```
SSE chunk → accumulate text → debounce 100ms → marked.parse() → DOMPurify.sanitize() → innerHTML
                                                                                         ↓ (on finish only)
                                                                                    hljs.highlightElement()
                                                                                    addCodeCopyButtons()
```

**Changes needed in `chat.js`:**

1. **Configure DOMPurify explicitly** (new, in constructor):
   - Create a `DOMPURIFY_CONFIG` constant with allowed tags and attributes.
   - Pass to `DOMPurify.sanitize(rawHtml, DOMPURIFY_CONFIG)` in `renderMarkdown()`.

2. **Configure marked.js renderer for links** (new, in constructor):
   - Set `target="_blank"` and `rel="noopener noreferrer"` on all links.
   - Use a custom renderer to add `class` attributes for language-specific code blocks.

3. **Improve `simpleFormat()` fallback** (minor polish):
   - The existing fallback is basic but functional. No changes needed unless marked.js fails to load.

4. **Add streaming code fence handling** (defensive):
   - Before calling `marked.parse()` during streaming, check for unclosed code fences (odd number of ` ``` `) and temporarily close them to prevent rendering artifacts.

#### 2. CSS Enhancements (modify `chat.css`)

**Changes needed:**
1. **Link styling in messages**: Add styles for `a` tags within `.message-body` (color, underline, hover state).
2. **Image handling**: Add `max-width: 100%` for any images that might appear in markdown.
3. **Nested list styling**: Ensure nested `ul`/`ol` have proper indentation.
4. **Task list styling**: Style `input[type="checkbox"]` for GFM task lists if needed.

#### 3. HTML Changes (modify `chat.html`)

**No changes needed.** All three CDN scripts are already loaded and working.

### Quickstart

See `quickstart.md` for developer setup instructions.

---

## Post-Design Constitution Re-check

No constitution principles defined — no violations. The design is minimal and modifies only existing files.
