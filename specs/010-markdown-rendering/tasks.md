# Tasks: Markdown Response Rendering

**Input**: Design documents from `/specs/010-markdown-rendering/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: No test tasks generated — not explicitly requested in the feature specification.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: Spring Boot backend with vanilla JS frontend
- Frontend JS: `src/main/resources/static/js/chat.js`
- Frontend CSS: `src/main/resources/static/css/chat.css`
- HTML template: `src/main/resources/templates/chat.html`

---

## Phase 1: Setup

**Purpose**: No new project setup needed — this feature modifies existing files only. This phase validates the existing foundation.

- [X] T001 Verify marked.js, highlight.js, and DOMPurify CDN scripts load successfully in `src/main/resources/templates/chat.html`
- [X] T002 Verify existing `renderMarkdown()` method works with basic markdown input in `src/main/resources/static/js/chat.js`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure changes that all user stories depend on — DOMPurify hardening and marked.js renderer configuration.

**CRITICAL**: No user story work can begin until this phase is complete.

- [X] T003 Configure DOMPurify with explicit allowlist in `src/main/resources/static/js/chat.js` — create a `DOMPURIFY_CONFIG` constant with allowed tags (p, h1-h6, ul, ol, li, table, thead, tbody, tr, th, td, blockquote, pre, code, em, strong, a, hr, br, img, span, div, del, sup, sub) and allowed attributes (href, src, alt, title, class, id, target). Block script, iframe, object, embed, form, input, style tags and all event handlers. Pass config to `DOMPurify.sanitize()` in `renderMarkdown()`.
- [X] T004 Configure marked.js custom renderer in `src/main/resources/static/js/chat.js` — in the constructor, create a custom renderer that adds `target="_blank"` and `rel="noopener noreferrer"` to all links, and ensures fenced code blocks output language class on `<code>` elements for highlight.js compatibility.
- [X] T005 Update `renderMarkdown()` in `src/main/resources/static/js/chat.js` to use the new DOMPurify config and custom renderer.

**Checkpoint**: Foundation ready — DOMPurify is locked down, marked.js renderer is configured. User story implementation can now begin.

---

## Phase 3: User Story 1 — View Formatted AI Responses (Priority: P1) MVP

**Goal**: AI responses display with proper visual formatting — headings, bold, italic, lists, tables, blockquotes, and links are all visually distinct and correctly rendered.

**Independent Test**: Send a prompt that produces a response with multiple markdown elements and verify each element renders with appropriate visual formatting.

### Implementation for User Story 1

- [X] T006 [P] [US1] Add link styling for `a` tags within `.message-body` in `src/main/resources/static/css/chat.css` — color, underline on hover, cursor pointer, and distinct visited state.
- [X] T007 [P] [US1] Add image handling styles in `src/main/resources/static/css/chat.css` — `.message-body img` with `max-width: 100%`, `height: auto`, `border-radius: 4px`, and `margin: 8px 0`.
- [X] T008 [P] [US1] Add nested list styling in `src/main/resources/static/css/chat.css` — ensure `.message-body ul ul`, `.message-body ol ol`, and mixed nesting have proper indentation (additional `padding-left`) and distinct bullet styles per nesting level.
- [X] T009 [US1] Verify all standard markdown elements render correctly by testing with a comprehensive markdown sample containing h1-h6, bold, italic, strikethrough, ordered lists, unordered lists, nested lists, tables, blockquotes, inline code, code blocks, links, and horizontal rules in `src/main/resources/static/js/chat.js`.

**Checkpoint**: User Story 1 complete — all markdown elements render with correct visual formatting.

---

## Phase 4: User Story 2 — Progressive Streaming with Formatting (Priority: P1)

**Goal**: AI responses render formatted markdown progressively as streaming chunks arrive, without layout jumps or flashing.

**Independent Test**: Send a prompt that generates a long response and observe formatting is applied continuously as text streams in.

### Implementation for User Story 2

- [X] T010 [US2] Add streaming code fence handling in `src/main/resources/static/js/chat.js` — in the debounce render callback inside `appendToAssistantMessage()`, before calling `marked.parse()`, check for unclosed code fences (count occurrences of triple backticks; if odd, append a closing fence to a temporary copy of the text). This prevents rendering artifacts from incomplete code blocks during streaming.
- [X] T011 [US2] Verify auto-scroll behavior in `src/main/resources/static/js/chat.js` — confirm `shouldAutoScroll()` with 100px threshold works correctly: scrolls when user is at bottom, does NOT scroll when user has scrolled up. No code changes expected if existing implementation is correct.

**Checkpoint**: User Story 2 complete — streaming responses render progressively with proper formatting and no layout artifacts.

---

## Phase 5: User Story 3 — Code Block Display with Syntax Highlighting (Priority: P2)

**Goal**: Fenced code blocks display with syntax highlighting and per-block copy buttons.

**Independent Test**: Send a prompt that produces a response containing a fenced code block and verify it renders with syntax coloring and a functional copy button.

### Implementation for User Story 3

- [X] T012 [US3] Verify highlight.js applies syntax highlighting correctly in `finishAssistantMessage()` in `src/main/resources/static/js/chat.js` — confirm language classes from marked.js renderer (T004) are passed through DOMPurify (class attribute must be in allowlist from T003) and `hljs.highlightElement()` picks them up.
- [X] T013 [US3] Verify code block copy buttons work in `addCodeCopyButtons()` in `src/main/resources/static/js/chat.js` — confirm the "Copy" button appears on hover, copies code text to clipboard, and shows "Copied!" confirmation for 2 seconds.

**Checkpoint**: User Story 3 complete — code blocks have syntax highlighting and functional copy buttons.

---

## Phase 6: User Story 4 — Copy Full Response (Priority: P2)

**Goal**: Users can copy the full AI response with formatting preserved for rich-text editors and clean plain text for plain-text editors.

**Independent Test**: Render a markdown response, click the copy button, and paste into both a rich-text editor and a plain-text editor.

### Implementation for User Story 4

- [X] T014 [US4] Verify `createCopyButton()` and `copyToClipboard()` in `src/main/resources/static/js/chat.js` — confirm the ClipboardItem API writes both `text/html` (rendered HTML) and `text/plain` (raw markdown from `dataset.raw`) to the clipboard. Verify fallback to `navigator.clipboard.writeText()` when ClipboardItem is unsupported.
- [X] T015 [US4] Verify copy button visibility and feedback in `src/main/resources/static/css/chat.css` — confirm `.copy-button` appears on hover (opacity transition), shows "Copied!" with green background for 2 seconds after click, and is positioned correctly on the message content.

**Checkpoint**: User Story 4 complete — copy button works with both rich-text and plain-text clipboard formats.

---

## Phase 7: User Story 5 — Safe Rendering Without Security Risks (Priority: P1)

**Goal**: All AI-generated markdown is sanitized before rendering — no scripts, event handlers, or dangerous embedded elements can execute.

**Independent Test**: Inject a response containing script tags, event handlers, iframes, and malicious HTML. Verify none execute or render as active elements.

### Implementation for User Story 5

- [X] T016 [US5] Test DOMPurify sanitization in `renderMarkdown()` in `src/main/resources/static/js/chat.js` — manually test with payloads containing `<script>alert(1)</script>`, `<img onerror="alert(1)">`, `<iframe src="evil.com">`, `<a href="javascript:alert(1)">`, and `<div onmouseover="alert(1)">`. Verify all are stripped or neutralized by the config from T003.
- [X] T017 [US5] Verify `simpleFormat()` fallback in `src/main/resources/static/js/chat.js` is also safe — confirm the fallback uses `escapeHtml()` before any formatting, preventing XSS even when marked.js and DOMPurify are unavailable.

**Checkpoint**: User Story 5 complete — zero XSS bypass incidents with all tested payloads.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Improvements that affect multiple user stories.

- [X] T018 [P] Remove debug `console.log` statements from SSE handling in `streamResponse()` in `src/main/resources/static/js/chat.js` (lines 449, 450, 454, 474) — these `[SSE Debug]` logs should not be in production.
- [X] T019 [P] Add CSS for GFM task list checkboxes in `src/main/resources/static/css/chat.css` — style `input[type="checkbox"]` inside `.message-body` as non-interactive visual indicators if GFM task lists appear in responses.
- [X] T020 Validate full quickstart checklist from `specs/010-markdown-rendering/quickstart.md` — run through all 13 testing checklist items end-to-end in the browser.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — validation only
- **Foundational (Phase 2)**: Depends on Setup — BLOCKS all user stories
- **User Stories (Phases 3–7)**: All depend on Foundational phase completion
  - US1, US2, US5 are P1 priority — implement first
  - US3, US4 are P2 priority — implement after P1 stories
- **Polish (Phase 8)**: Depends on all user stories being complete

### User Story Dependencies

- **US1 (View Formatted Responses)**: Can start after Phase 2 — no dependencies on other stories
- **US2 (Streaming with Formatting)**: Can start after Phase 2 — independent of US1 (both modify different parts of chat.js)
- **US3 (Code Block Highlighting)**: Can start after Phase 2 — depends on T003 (DOMPurify allowing `class` attribute) and T004 (renderer outputting language classes)
- **US4 (Copy Full Response)**: Can start after Phase 2 — independent of other stories
- **US5 (Safe Rendering)**: Can start after Phase 2 — directly validates T003 (DOMPurify config)

### Parallel Opportunities

- T006, T007, T008 (US1 CSS tasks) can all run in parallel — different CSS selectors, no conflicts
- T018, T019 (Polish) can run in parallel — different files/sections
- US1 and US2 can be worked on in parallel — US1 is CSS-focused, US2 is JS-focused
- US3 and US4 can be worked on in parallel — different functionality areas

---

## Parallel Example: User Story 1

```bash
# Launch all CSS tasks for User Story 1 together:
Task: "T006 — Add link styling in chat.css"
Task: "T007 — Add image handling styles in chat.css"
Task: "T008 — Add nested list styling in chat.css"
```

## Parallel Example: Foundational Phase

```bash
# T003 and T004 modify different sections of chat.js constructor — can be parallelized:
Task: "T003 — Configure DOMPurify allowlist"
Task: "T004 — Configure marked.js custom renderer"
# Then T005 depends on both T003 and T004:
Task: "T005 — Update renderMarkdown() to use new config and renderer"
```

---

## Implementation Strategy

### MVP First (User Stories 1 + 2 + 5)

1. Complete Phase 1: Setup validation
2. Complete Phase 2: Foundational (DOMPurify config + marked.js renderer)
3. Complete Phase 3: US1 — View Formatted Responses (CSS polish)
4. Complete Phase 4: US2 — Streaming with Formatting (code fence handling)
5. Complete Phase 7: US5 — Safe Rendering (security validation)
6. **STOP and VALIDATE**: All P1 stories independently testable
7. Deploy/demo if ready

### Incremental Delivery

1. Setup + Foundational → Foundation ready
2. Add US1 (formatting) + US2 (streaming) + US5 (security) → MVP! Test independently
3. Add US3 (code highlighting) → Test independently
4. Add US4 (copy) → Test independently
5. Polish phase → Final validation

---

## Notes

- [P] tasks = different files or non-overlapping sections, no dependencies
- [Story] label maps task to specific user story for traceability
- This feature modifies only 2 existing files: `chat.js` and `chat.css`
- No new files created; `chat.html` needs no changes
- The existing implementation is ~85% complete — most tasks are verification/hardening, not greenfield
- Commit after each phase or logical group
- Stop at any checkpoint to validate story independently
