# Tasks: Response Rendering

**Input**: Design documents from `/specs/009-response-rendering/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, quickstart.md

**Tests**: No automated tests requested. Verification is via manual browser testing per quickstart.md.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Frontend files**: `src/main/resources/static/` (JS, CSS)
- **Templates**: `src/main/resources/templates/` (HTML)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Add the DOMPurify dependency required by all user stories

- [X] T001 Add DOMPurify v3.x CDN script tag after highlight.js in `src/main/resources/templates/chat.html`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Comprehensive markdown CSS styling and XSS sanitization that ALL user stories depend on

**Warning**: No user story work can begin until this phase is complete

- [X] T002 [P] Add heading styles (h1-h6) with progressive font sizes, bottom borders on h1/h2, margins, and font-weight 600 within `.message-body` scope in `src/main/resources/static/css/chat.css`
- [X] T003 [P] Add table styles (table, thead, tbody, tr, th, td) with border-collapse, 1px solid borders, header background #f6f8fa, alternating row colors, cell padding 8px 12px, and overflow-x auto wrapper within `.message-body` scope in `src/main/resources/static/css/chat.css`
- [X] T004 [P] Add blockquote styles with left border 3px solid #667eea, background #f8f9ff, italic text, and padding within `.message-body` scope in `src/main/resources/static/css/chat.css`
- [X] T005 [P] Add horizontal rule styles (hr) with 1px solid #e0e0e0 and 16px vertical margin, plus explicit strong (font-weight 700) and em (font-style italic) styles within `.message-body` scope in `src/main/resources/static/css/chat.css`
- [X] T006 [P] Add responsive overrides at existing 768px and 480px breakpoints for table horizontal scroll, code block font size reduction, and message content max-width increase to 90% in `src/main/resources/static/css/chat.css`
- [X] T007 [P] Add `.code-copy-button` styles with position absolute top-right of pre block, matching existing `.copy-button` appearance, opacity 0 by default and visible on `pre:hover` in `src/main/resources/static/css/chat.css`
- [X] T008 Integrate DOMPurify sanitization into `renderMarkdown()` method — wrap `marked.parse()` output with `DOMPurify.sanitize()` before returning, with graceful fallback if DOMPurify is not loaded, in `src/main/resources/static/js/chat.js`

**Checkpoint**: Foundation ready — markdown elements are fully styled, HTML is sanitized. User story implementation can now begin.

---

## Phase 3: User Story 1 - Rich Markdown Response Display (Priority: P1) MVP

**Goal**: AI responses render with proper visual formatting — headings, tables, lists, code blocks, bold, blockquotes — with zero raw markdown syntax visible to the user.

**Independent Test**: Send "Explain the differences between LLC, Corporation, and Partnership" and verify headings appear larger/bolder, lists are indented with bullets, bold text is emphasized, and any tables have visible borders and aligned columns.

### Implementation for User Story 1

- [X] T009 [US1] Store raw markdown text as `data-raw` attribute on the `.message-body` element when `finishAssistantMessage()` sets innerHTML, so raw content is preserved for copy operations, in `src/main/resources/static/js/chat.js`
- [X] T010 [US1] Add code block copy buttons — in `finishAssistantMessage()`, after syntax highlighting, iterate all `pre` elements, extract code text content, create a `.code-copy-button` button element with click handler that calls `navigator.clipboard.writeText()`, and append to each pre block, in `src/main/resources/static/js/chat.js`
- [ ] T011 [US1] Verify emoji rendering works correctly in rendered markdown — test that risk indicator emojis (red/green/yellow circles) from contract analysis responses display properly within rendered HTML elements in the browser

**Checkpoint**: User Story 1 complete — all AI responses display with rich formatting, code blocks have copy buttons, XSS is prevented.

---

## Phase 4: User Story 2 - Real-Time Formatted Streaming (Priority: P2)

**Goal**: Markdown formatting appears progressively during SSE streaming instead of only after the [DONE] marker. Scroll position remains stable when user is reading earlier content.

**Independent Test**: Send a question that produces a long response. Observe that headings and bold text appear formatted during streaming. Scroll up during streaming and verify the view does not jump.

### Implementation for User Story 2

- [X] T012 [US2] Add `renderState` object to ChatApp class — initialize with `accumulatedText: ''`, `lastRenderLength: 0`, `renderTimer: null`, `isUserScrolled: false` when a new assistant message stream begins (in the method that creates the assistant message element), in `src/main/resources/static/js/chat.js`
- [X] T013 [US2] Rewrite `appendToAssistantMessage()` — instead of setting `.textContent`, append text to `renderState.accumulatedText`, then schedule a debounced render via `clearTimeout`/`setTimeout` (100ms delay) that calls `renderMarkdown()` on the full accumulated text and sets `.innerHTML` with the result, in `src/main/resources/static/js/chat.js`
- [X] T014 [US2] Update `finishAssistantMessage()` — cancel any pending debounce timer, do a final `renderMarkdown()` on `renderState.accumulatedText`, set `.innerHTML`, store raw text in `data-raw` attribute, apply `hljs.highlightElement()` on all pre code blocks, add code block copy buttons, add message copy button, then clear `renderState`, in `src/main/resources/static/js/chat.js`
- [X] T015 [US2] Implement smart auto-scroll — add `shouldAutoScroll()` method that returns true if scroll position is within 100px of bottom, add `smartScroll()` method that only scrolls to bottom if `shouldAutoScroll()` was true before the render. Replace all `scrollToBottom()` calls during streaming with `smartScroll()`. Keep `scrollToBottom()` for user-sent messages and initial load, in `src/main/resources/static/js/chat.js`

**Checkpoint**: User Story 2 complete — streaming shows formatted content progressively, scroll position is stable.

---

## Phase 5: User Story 3 - Copy and Export Formatted Content (Priority: P3)

**Goal**: Copy button produces dual-format clipboard content (HTML for rich-text editors, markdown for plain-text editors). Code block copy buttons copy only raw code.

**Independent Test**: Click Copy on a formatted response, paste into Google Docs — formatting (headings, bold, lists) should be preserved. Paste into a plain-text editor — clean markdown should appear.

### Implementation for User Story 3

- [X] T016 [US3] Create `copyToClipboard(rawMarkdown, renderedHtml)` async method — use `navigator.clipboard.write()` with a `ClipboardItem` containing `text/html` blob (renderedHtml) and `text/plain` blob (rawMarkdown), with fallback to `navigator.clipboard.writeText(rawMarkdown)` on error, in `src/main/resources/static/js/chat.js`
- [X] T017 [US3] Update `createCopyButton()` — retrieve raw markdown from the message element's `data-raw` attribute and rendered HTML from `.innerHTML`, pass both to the new `copyToClipboard()` method instead of calling `navigator.clipboard.writeText()` directly, in `src/main/resources/static/js/chat.js`

**Checkpoint**: User Story 3 complete — copy produces rich-text formatting in Google Docs/Word and clean markdown in plain-text editors.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final validation and edge case handling

- [ ] T018 Verify malformed markdown graceful degradation — test responses with unclosed bold markers, broken table syntax, and deeply nested lists (4+ levels) to confirm they render as readable content without raw syntax symbols, in browser
- [ ] T019 Verify responsive rendering — test on 320px, 768px, 1024px, and 2560px viewport widths to confirm tables scroll horizontally on narrow screens and no content overflows, in browser
- [ ] T020 Run quickstart.md validation — execute all 5 manual test scenarios from `specs/009-response-rendering/quickstart.md` and confirm all pass

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — start immediately
- **Foundational (Phase 2)**: Depends on Phase 1 (DOMPurify must be loaded before sanitization code)
- **User Story 1 (Phase 3)**: Depends on Phase 2 (needs CSS styles and sanitization)
- **User Story 2 (Phase 4)**: Depends on Phase 3 (builds on finishAssistantMessage changes from US1)
- **User Story 3 (Phase 5)**: Depends on Phase 3 (needs `data-raw` attribute set by US1)
- **Polish (Phase 6)**: Depends on all user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Foundational (Phase 2) — no dependencies on other stories
- **User Story 2 (P2)**: Depends on User Story 1 — rewrites `appendToAssistantMessage()` and `finishAssistantMessage()` which US1 modifies
- **User Story 3 (P3)**: Depends on User Story 1 — uses `data-raw` attribute established in US1. Can run in parallel with US2 (modifies different methods)

### Within Each User Story

- All tasks within a phase are sequential unless marked [P]
- Commit after each task or logical group

### Parallel Opportunities

- **Phase 2**: Tasks T002–T007 (CSS rules) can ALL run in parallel since they target different CSS rule sections in the same file. T008 (JS sanitization) can also run in parallel with CSS tasks.
- **Phase 3-5**: US2 and US3 can potentially run in parallel after US1, as they modify different methods (US2: appendToAssistantMessage/smartScroll, US3: createCopyButton/copyToClipboard)

---

## Parallel Example: Phase 2 (Foundational CSS)

```bash
# Launch all CSS styling tasks in parallel (different rule sections, same file):
Task: "T002 - Add heading styles in chat.css"
Task: "T003 - Add table styles in chat.css"
Task: "T004 - Add blockquote styles in chat.css"
Task: "T005 - Add hr/strong/em styles in chat.css"
Task: "T006 - Add responsive overrides in chat.css"
Task: "T007 - Add code-copy-button styles in chat.css"

# JS sanitization can run in parallel with CSS:
Task: "T008 - Integrate DOMPurify in chat.js"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (add DOMPurify CDN)
2. Complete Phase 2: Foundational (CSS styles + sanitization)
3. Complete Phase 3: User Story 1 (rich rendering + code block copy)
4. **STOP and VALIDATE**: Test with quickstart scenarios 1 and 2
5. Deploy/demo if ready — immediate visual improvement for all users

### Incremental Delivery

1. Complete Setup + Foundational → Foundation ready
2. Add User Story 1 → Test independently → Deploy (MVP — rich formatting visible!)
3. Add User Story 2 → Test independently → Deploy (streaming now shows formatted text)
4. Add User Story 3 → Test independently → Deploy (copy preserves formatting)
5. Each story adds value without breaking previous stories

---

## Notes

- All changes are to 3 frontend files only: `chat.html`, `chat.js`, `chat.css`
- No Maven build required — static files are served directly by Spring Boot
- No backend changes — SSE streaming protocol remains unchanged
- [P] tasks = different CSS sections or different JS methods, no conflicts
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
