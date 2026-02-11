# Quickstart: Markdown Response Rendering

**Feature**: 010-markdown-rendering
**Date**: 2026-02-11

## Prerequisites

- Java 25 (for running the Spring Boot backend)
- PostgreSQL 16 running locally (or via Docker)
- Redis running locally (for session management)
- A modern browser (Chrome, Firefox, Safari, or Edge)

## Getting Started

### 1. Start the Backend

```bash
cd /home/mostafa/Advansys/Legal\ AI/legal-ai-assistant
./mvnw spring-boot:run
```

### 2. Open the Chat Interface

Navigate to `http://localhost:8080/chat` in your browser (login required).

### 3. Test Markdown Rendering

Send a message that prompts a markdown-rich response, for example:

> "Explain the key elements of a contract with examples, including a table comparing different contract types."

### Files to Modify

| File | Purpose |
|------|---------|
| `src/main/resources/static/js/chat.js` | Markdown rendering logic, DOMPurify config, streaming handling |
| `src/main/resources/static/css/chat.css` | Styling for rendered markdown elements (links, images, nested lists) |
| `src/main/resources/templates/chat.html` | No changes expected — CDN scripts already loaded |

### Key Methods in `chat.js`

| Method | Responsibility |
|--------|---------------|
| `renderMarkdown(text)` | Parses markdown via marked.js, sanitizes via DOMPurify |
| `appendToAssistantMessage(text)` | Accumulates streaming chunks, triggers debounced rendering |
| `finishAssistantMessage()` | Final render, applies highlight.js, adds copy buttons |
| `simpleFormat(text)` | Fallback renderer if marked.js is unavailable |
| `addCodeCopyButtons(messageBody)` | Adds copy buttons to `<pre>` code blocks |
| `createCopyButton(messageBody)` | Creates full-message copy button (rich-text + plain-text) |

### Testing Checklist

- [ ] Headings (h1–h6) render with proper hierarchy
- [ ] Bold, italic, and strikethrough display correctly
- [ ] Ordered and unordered lists render with proper indentation
- [ ] Tables render with borders and alternating row colors
- [ ] Code blocks display with syntax highlighting and copy button
- [ ] Inline code has distinct background styling
- [ ] Blockquotes display with left border
- [ ] Links are clickable and open in new tab
- [ ] Streaming responses render progressively without flashing
- [ ] XSS payloads (script tags, event handlers) are stripped
- [ ] Copy button copies both rich-text and plain-text to clipboard
- [ ] Long responses (5000+ words) render without browser lag
- [ ] Auto-scroll works when at bottom; does not jump when scrolled up
