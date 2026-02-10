# Implementation Plan: Response Rendering

**Branch**: `009-response-rendering` | **Date**: 2026-02-10 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/009-response-rendering/spec.md`

## Summary

Enhance the chat UI to render AI responses with rich markdown formatting (headings, tables, code blocks, lists, blockquotes) similar to ChatGPT, add progressive rendering during SSE streaming, XSS sanitization via DOMPurify, smart auto-scroll behavior, and rich-text clipboard support. This is a frontend-only feature modifying 3 files: `chat.html`, `chat.js`, and `chat.css`.

## Technical Context

**Language/Version**: JavaScript (ES2020+, browser-native), CSS3, HTML5
**Primary Dependencies**: marked.js v11.1.1 (existing), highlight.js v11.9.0 (existing), DOMPurify v3.x (new CDN addition)
**Storage**: N/A (no backend changes — localStorage for message history is existing)
**Testing**: Manual browser testing (visual rendering verification)
**Target Platform**: Modern browsers — Chrome 90+, Firefox 90+, Safari 15+, Edge 90+
**Project Type**: Web application (Spring Boot backend + Thymeleaf/JS frontend)
**Performance Goals**: Progressive rendering within 100ms debounce; no frame drops during streaming
**Constraints**: No build tools (vanilla JS, CDN dependencies); must not break existing SSE streaming pipeline
**Scale/Scope**: 3 files modified, ~200 lines CSS added, ~150 lines JS modified/added

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution is not configured (placeholder template). No gates to enforce. Proceeding.

## Project Structure

### Documentation (this feature)

```text
specs/009-response-rendering/
├── plan.md              # This file
├── research.md          # Phase 0 output - technology decisions
├── data-model.md        # Phase 1 output - client-side data structures
├── quickstart.md        # Phase 1 output - implementation guide
├── checklists/
│   └── requirements.md  # Specification quality checklist
└── tasks.md             # Phase 2 output (created by /speckit.tasks)
```

### Source Code (repository root)

```text
src/main/resources/
├── templates/
│   └── chat.html              # MODIFY: Add DOMPurify CDN script
└── static/
    ├── js/
    │   └── chat.js            # MODIFY: Progressive rendering, smart scroll, rich copy
    └── css/
        └── chat.css           # MODIFY: Complete markdown element styling
```

**Structure Decision**: No new files needed. All changes are to 3 existing frontend files. The feature is purely a UI rendering enhancement with no backend changes.

## Complexity Tracking

No constitution violations to justify.

## Detailed Design

### Change 1: Comprehensive Markdown CSS (`chat.css`)

**Addresses**: FR-001, FR-002, FR-008, FR-010

Add CSS rules within `.message-body` scope for all markdown elements currently unstyled:

**Headings** (`h1` through `h6`):
- Progressive font sizes: h1 (1.5em) → h6 (0.85em)
- Bottom border on h1 and h2 for visual separation
- Consistent margins (16px top, 8px bottom)
- Font weight: 600

**Tables** (`table`, `thead`, `tbody`, `tr`, `th`, `td`):
- Full-width with `border-collapse: collapse`
- 1px solid borders (#e0e0e0)
- Header row with light gray background (#f6f8fa) and bold text
- Alternating row colors on `tbody tr:nth-child(even)`
- Cell padding: 8px 12px
- Wrapped in a scrollable container (`overflow-x: auto`) for mobile responsiveness

**Blockquotes**:
- Left border (3px solid #667eea — matching the app's purple accent)
- Light background (#f8f9ff)
- Italic text with padding

**Horizontal rules** (`hr`):
- Subtle 1px solid line (#e0e0e0), 16px vertical margin

**Strong/Em**:
- Explicit `font-weight: 700` for strong
- Explicit `font-style: italic` for em

**Responsive overrides** (existing breakpoints at 768px and 480px):
- Tables: horizontal scroll container
- Code blocks: smaller font size
- Message content max-width: increase to 90% on mobile

### Change 2: DOMPurify Integration (`chat.html` + `chat.js`)

**Addresses**: FR-004

**chat.html**: Add DOMPurify v3.x CDN script after highlight.js:
```html
<script src="https://cdn.jsdelivr.net/npm/dompurify@3.2.4/dist/purify.min.js"></script>
```

**chat.js** — modify `renderMarkdown()`:
```javascript
renderMarkdown(text) {
    if (typeof marked !== 'undefined') {
        try {
            const rawHtml = marked.parse(text);
            if (typeof DOMPurify !== 'undefined') {
                return DOMPurify.sanitize(rawHtml);
            }
            return rawHtml;
        } catch (e) {
            console.error('Markdown parsing error:', e);
            return this.escapeHtml(text).replace(/\n/g, '<br>');
        }
    }
    return this.simpleFormat(text);
}
```

### Change 3: Progressive Rendering During Streaming (`chat.js`)

**Addresses**: FR-005, FR-009

Replace the current `appendToAssistantMessage()` which appends plain text with a debounced re-render approach:

1. Store accumulated raw text in a `renderState` object (not in `.textContent`)
2. On each SSE chunk: append to `renderState.accumulatedText`
3. Debounce: schedule a `renderMarkdown()` call 100ms after the last chunk
4. On render: set `.innerHTML` with sanitized parsed HTML
5. On `[DONE]`: cancel debounce, do final render, apply syntax highlighting

Key implementation detail: During streaming, temporarily disable `hljs.highlightElement()` calls (expensive) — only apply on `[DONE]`.

### Change 4: Smart Auto-Scroll (`chat.js`)

**Addresses**: FR-006

Replace current `scrollToBottom()` with scroll-position-aware version:

```javascript
shouldAutoScroll() {
    const container = this.messagesContainer;
    const threshold = 100; // pixels from bottom
    return container.scrollHeight - container.scrollTop - container.clientHeight < threshold;
}

smartScroll() {
    if (this.renderState?.isUserScrolled === false) {
        this.messagesContainer.scrollTop = this.messagesContainer.scrollHeight;
    }
}
```

Track `isUserScrolled` by checking scroll position before each append. Reset to `false` when a new message starts.

### Change 5: Rich-Text Copy (`chat.js`)

**Addresses**: FR-007

Upgrade `createCopyButton()` to write both `text/html` and `text/plain` to clipboard:

```javascript
async copyToClipboard(rawMarkdown, renderedHtml) {
    try {
        const htmlBlob = new Blob([renderedHtml], { type: 'text/html' });
        const textBlob = new Blob([rawMarkdown], { type: 'text/plain' });
        const item = new ClipboardItem({
            'text/html': htmlBlob,
            'text/plain': textBlob
        });
        await navigator.clipboard.write([item]);
    } catch (err) {
        // Fallback to plain text copy
        await navigator.clipboard.writeText(rawMarkdown);
    }
}
```

Store `rawMarkdown` on the message element as a `data-raw` attribute so the copy button can access it after rendering.

### Change 6: Code Block Copy Buttons (`chat.js`)

**Addresses**: FR-003

In `finishAssistantMessage()`, after syntax highlighting, add a copy button to each `<pre>` block:

```javascript
this.currentAssistantMessage.querySelectorAll('pre').forEach((preBlock) => {
    const codeContent = preBlock.querySelector('code')?.textContent || preBlock.textContent;
    const copyBtn = document.createElement('button');
    copyBtn.className = 'code-copy-button';
    copyBtn.textContent = 'Copy';
    copyBtn.addEventListener('click', async () => {
        await navigator.clipboard.writeText(codeContent);
        copyBtn.textContent = 'Copied!';
        setTimeout(() => { copyBtn.textContent = 'Copy'; }, 2000);
    });
    preBlock.style.position = 'relative';
    preBlock.appendChild(copyBtn);
});
```

CSS for `.code-copy-button`: positioned absolute top-right of `<pre>` block, same styling as existing `.copy-button`.
