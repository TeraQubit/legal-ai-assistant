# Quickstart: Response Rendering

**Feature**: 009-response-rendering
**Date**: 2026-02-10

## Prerequisites

- Running instance of the Legal AI Assistant (Java 25 + Spring Boot)
- PostgreSQL and Redis running (via `docker-compose up -d postgres redis`)
- Modern browser (Chrome 90+, Firefox 90+, Safari 15+, Edge 90+)

## Files to Modify

This feature modifies 3 existing frontend files only:

| File                                              | Changes                                                                |
| ------------------------------------------------- | ---------------------------------------------------------------------- |
| `src/main/resources/templates/chat.html`          | Add DOMPurify CDN script tag                                           |
| `src/main/resources/static/js/chat.js`            | Progressive rendering, smart scroll, rich copy, code block copy buttons |
| `src/main/resources/static/css/chat.css`          | Complete markdown element styling (headings, tables, blockquotes, etc.) |

## Implementation Order

1. **CSS first**: Add all markdown styling rules to `chat.css` — this gives immediate visual improvement even with the current render-on-complete behavior.
2. **DOMPurify**: Add the CDN script to `chat.html` and integrate sanitization in `renderMarkdown()`.
3. **Progressive rendering**: Modify `appendToAssistantMessage()` to debounce re-renders during streaming.
4. **Smart scroll**: Replace `scrollToBottom()` with scroll-position-aware auto-scroll.
5. **Rich copy**: Upgrade `createCopyButton()` to use `ClipboardItem` with dual MIME types.
6. **Code block copy**: Add per-code-block copy buttons in `finishAssistantMessage()`.

## Quick Verification

After implementation, verify with these manual tests:

```text
1. Send: "Explain the differences between LLC, Corporation, and Partnership"
   → Expect: Headings, bullet lists, bold terms rendered properly

2. Send: "Analyze the risks in this contract" (with a document uploaded)
   → Expect: Risk table with borders, emoji indicators, section headings

3. During a long streaming response, scroll UP
   → Expect: View stays where you scrolled, no jumping

4. Click Copy on a response, paste into Google Docs
   → Expect: Formatting preserved (headings, bold, lists)

5. Click Copy on a code block
   → Expect: Only the code text is copied
```

## No Build Step Required

All changes are to static frontend files served by Spring Boot. No Maven build is needed — just restart the application or rely on hot-reload if configured.
