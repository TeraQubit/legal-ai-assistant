# Research: Response Rendering

**Feature**: 009-response-rendering
**Date**: 2026-02-10

## Research Topic 1: Progressive Markdown Rendering During Streaming

**Decision**: Use incremental `marked.parse()` on the full accumulated text with a debounced re-render approach (every 100ms or on newline boundaries), rather than parsing individual chunks.

**Rationale**: Parsing individual SSE chunks in isolation produces broken HTML (e.g., a chunk may contain `**bold` without the closing `**`). Re-rendering the full accumulated text periodically is simpler, produces correct output, and avoids complex state tracking for incomplete markdown elements. The 100ms debounce prevents excessive DOM thrashing while keeping the UI responsive.

**Alternatives considered**:
- **Token-level incremental parser** (e.g., markdown-it with streaming plugin): More complex, requires maintaining parser state between chunks, and no mature library exists for marked.js. Rejected due to complexity.
- **Render only on newline boundaries**: Simpler but produces visible lag when the model is mid-paragraph. Rejected for poor UX on long paragraphs.
- **Replace marked.js with markdown-it**: markdown-it has a streaming-friendly API, but switching libraries introduces risk and marked.js already works well for full-text parsing. Not worth the migration.

## Research Topic 2: XSS Sanitization for User-Facing HTML

**Decision**: Add DOMPurify (v3.x) from CDN to sanitize all HTML produced by `marked.parse()` before setting `innerHTML`.

**Rationale**: The current implementation directly sets `innerHTML` with unsanitized marked.js output. If the AI model ever returns raw HTML or script tags in its response (intentionally or via prompt injection), this is a direct XSS vulnerability. DOMPurify is the industry-standard browser-side sanitizer, lightweight (~15KB), and specifically designed for this use case.

**Alternatives considered**:
- **marked.js `sanitize` option**: Deprecated in marked.js v5+. Not available.
- **Server-side sanitization**: Would require modifying the SSE streaming pipeline to parse and sanitize on the backend, adding latency and complexity. Rejected — sanitization is best done at the rendering boundary.
- **Custom regex sanitization**: Error-prone and impossible to get right. Rejected.

## Research Topic 3: Rich-Text Copy to Clipboard

**Decision**: Use the Clipboard API's `ClipboardItem` with both `text/html` and `text/plain` MIME types to support pasting into both rich-text and plain-text editors.

**Rationale**: The current implementation only copies plain markdown text via `navigator.clipboard.writeText()`. By using `navigator.clipboard.write()` with a `ClipboardItem` containing the rendered HTML as `text/html` and the original markdown as `text/plain`, paste operations will automatically use the appropriate format based on the destination editor.

**Alternatives considered**:
- **Copy only rendered HTML**: Loses the clean markdown source when pasting into plain-text editors. Rejected.
- **Copy only markdown text** (current approach): Users lose formatting when pasting into Google Docs, Word, email. This is the primary complaint. Rejected.

## Research Topic 4: Markdown CSS Styling for Chat UI

**Decision**: Add comprehensive CSS rules for all markdown elements (`h1-h6`, `blockquote`, `table`, `thead/tbody/tr/th/td`, `hr`, `strong`, `em`) within `.message-body`, styled to match modern chat interfaces (ChatGPT-like appearance).

**Rationale**: The current CSS only covers `p`, `ul/ol/li`, `code`, and `pre code`. Headings, tables, blockquotes, and horizontal rules have no specific styling, falling back to browser defaults which look inconsistent and unprofessional.

**Alternatives considered**:
- **Use a CSS framework** (e.g., Tailwind Typography): Adds a large dependency for styling a single component. Rejected — custom CSS for `.message-body` scoping is simpler and more controlled.
- **Use GitHub Markdown CSS**: Well-designed but includes many unneeded rules and would need heavy customization for chat bubble context. Rejected.

## Research Topic 5: Code Block Copy Button

**Decision**: Add individual copy buttons to each `<pre><code>` block (in addition to the existing message-level copy button), copying only the raw code content without markdown fencing.

**Rationale**: Users frequently want to copy a single code snippet from a response without getting the full message. This is a standard UX pattern in ChatGPT, GitHub, and documentation sites.

**Alternatives considered**:
- **Rely on manual text selection**: Poor UX, especially on mobile. Rejected.
- **Add code block copy via CSS-only tooltip**: Not possible — requires JavaScript for clipboard access. Rejected.

## Research Topic 6: Scroll Position Stability During Streaming

**Decision**: Use an "auto-scroll" approach: automatically scroll to bottom only if the user is already at/near the bottom (within 100px). If the user has scrolled up to read earlier content, do not auto-scroll.

**Rationale**: The current `scrollToBottom()` is called on every chunk append and on finish, which forcibly scrolls the user down even if they're reading earlier content. This is disruptive for long responses. ChatGPT uses the same "smart scroll" pattern.

**Alternatives considered**:
- **Always scroll to bottom** (current behavior): Disruptive when reading long responses. Rejected.
- **Never auto-scroll**: Requires user to manually scroll, missing new content. Rejected.
- **Scroll button (scroll-to-bottom FAB)**: Good addition but doesn't solve the core problem alone. Can be added as an enhancement.
