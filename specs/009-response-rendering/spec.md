# Feature Specification: Response Rendering

**Feature Branch**: `009-response-rendering`
**Created**: 2026-02-10
**Status**: Draft
**Input**: User description: "Ask the model to return the response in a well formatted way (may be markdown or HTML) and render that response in the UI so that the user could see a well formatted response like the one returned from chatgpt"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Rich Markdown Response Display (Priority: P1)

As a user chatting with the legal AI assistant, I want the AI's responses to be rendered with proper rich formatting (headings, bold text, lists, tables, code blocks) so that I can easily read and navigate complex legal analysis, similar to the experience provided by ChatGPT.

**Why this priority**: This is the core value of the feature. Without proper rich rendering, responses appear as raw text or poorly formatted content, making complex legal analysis difficult to read and reducing user trust in the system.

**Independent Test**: Can be fully tested by sending a legal question that triggers a multi-section response with headings, bullet points, and bold text, and verifying the rendered output displays proper visual hierarchy with styled headings, indented lists, and emphasized text.

**Acceptance Scenarios**:

1. **Given** a user sends a legal question, **When** the AI responds with markdown-formatted text (headings, bold, lists), **Then** the response is rendered with proper visual formatting — headings appear larger and bolder, lists are indented with bullets/numbers, and bold text is visually emphasized.
2. **Given** a user sends a contract analysis request, **When** the AI responds with a risk summary table, **Then** the table is rendered with visible borders, aligned columns, and proper header styling.
3. **Given** a user sends a question that produces a response with inline code or code blocks, **Then** inline code appears with a distinct background and monospace font, and code blocks appear in a styled container with syntax highlighting.
4. **Given** a user receives a response with nested content (lists within lists, bold within list items), **Then** the nesting is visually clear with proper indentation and styling inheritance.

---

### User Story 2 - Real-Time Formatted Streaming (Priority: P2)

As a user, I want to see the AI's response being formatted progressively as it streams in, so that I don't have to wait for the entire response to complete before seeing properly formatted text.

**Why this priority**: The system already uses SSE streaming. Currently, raw text accumulates during streaming and only gets formatted after the stream completes. Progressive formatting during streaming significantly improves the perceived responsiveness and user experience.

**Independent Test**: Can be tested by sending a question that produces a long response, and observing that partial markdown formatting (e.g., headings, bold text) appears during streaming rather than only after the "[DONE]" marker.

**Acceptance Scenarios**:

1. **Given** the AI is streaming a response, **When** a complete markdown element (e.g., a heading, a bold phrase, a completed list item) has been received, **Then** that element is rendered with its final formatting while the rest of the response continues streaming.
2. **Given** the AI is streaming a long response, **When** the user is reading earlier content, **Then** the view does not jump or reflow disruptively as new content is formatted below.
3. **Given** the AI stream completes with the "[DONE]" marker, **Then** the final rendered output matches what would be produced by a single full-text markdown render (no formatting artifacts from incremental rendering).

---

### User Story 3 - Copy and Export Formatted Content (Priority: P3)

As a user, I want to be able to copy the AI's response in a useful format so that I can paste it into documents, emails, or other tools while preserving the formatting.

**Why this priority**: Users frequently need to share or reference legal analysis in other documents. Copying should produce useful output without requiring manual reformatting.

**Independent Test**: Can be tested by clicking the copy button on a formatted response and pasting into a rich-text editor (e.g., Google Docs, Word) and verifying formatting is preserved, or pasting into a plain-text editor and verifying clean markdown is produced.

**Acceptance Scenarios**:

1. **Given** a user clicks the "Copy" button on a formatted response, **When** they paste into a rich-text editor, **Then** the pasted content preserves headings, bold text, lists, and table structure.
2. **Given** a user clicks the "Copy" button on a formatted response, **When** they paste into a plain-text editor, **Then** the pasted content contains the original markdown source text (readable and well-structured).
3. **Given** a response contains a code block, **When** the user clicks the code block's copy button, **Then** only the raw code content is copied without formatting markers.

---

### Edge Cases

- What happens when the AI returns malformed or incomplete markdown (e.g., unclosed bold markers, broken table syntax)? The renderer should gracefully degrade and display the content as readable plain text rather than showing raw markdown symbols.
- What happens when a response contains extremely long unbroken text (e.g., a single paragraph with 2000+ words)? The text should wrap properly within the message container without horizontal scrolling.
- What happens when a response contains special characters or HTML entities in the markdown? The content should be sanitized to prevent XSS attacks while still rendering intended formatting.
- What happens when a response contains deeply nested lists (4+ levels)? The nesting should remain visually distinguishable up to a reasonable depth (3-4 levels), with deeper levels flattening gracefully.
- What happens when the user's device has a narrow screen (mobile)? Tables should become horizontally scrollable, and other formatted elements should adapt to the available width.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST render AI responses as rich formatted content, converting markdown syntax into visually styled HTML elements (headings, lists, tables, bold, italic, code blocks, blockquotes).
- **FR-002**: System MUST render markdown tables with visible borders, alternating row colors, and proper column alignment matching the data's intended structure.
- **FR-003**: System MUST render code blocks with syntax highlighting, a distinct visual container, and a dedicated copy button for each code block.
- **FR-004**: System MUST sanitize all rendered HTML to prevent cross-site scripting (XSS) attacks — no raw HTML from the AI response should be executed.
- **FR-005**: System MUST progressively render formatting during response streaming, applying markdown rendering to completed elements without waiting for the full response.
- **FR-006**: System MUST maintain scroll position stability during streaming — if the user is reading earlier content, new content appearing below must not cause disruptive reflow or scroll jumping.
- **FR-007**: System MUST provide a copy button on each assistant message that copies content in a format suitable for pasting into both rich-text and plain-text destinations.
- **FR-008**: System MUST render responses responsively across desktop, tablet, and mobile screen sizes — tables become horizontally scrollable on narrow screens, and all content remains readable.
- **FR-009**: System MUST gracefully handle malformed markdown by rendering it as readable plain text rather than displaying raw syntax symbols or broken layouts.
- **FR-010**: System MUST render emoji characters correctly within formatted responses (e.g., risk indicators like red/green circles used in contract analysis).

### Key Entities

- **Chat Message**: A single message in the conversation, containing raw content (markdown text from the AI), rendered content (the HTML displayed to the user), message type (user or assistant), and timestamp.
- **Format Element**: A discrete renderable unit within a response — a heading, paragraph, list, table, code block, or inline formatting span — that can be independently rendered during streaming.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: All AI responses display with proper visual hierarchy — headings, lists, tables, bold text, and code blocks are visually distinct and correctly styled, with zero raw markdown syntax visible to the user.
- **SC-002**: Users can read and navigate a multi-section legal analysis response (5+ sections with headings) in under 30 seconds, compared to the current experience of scanning unformatted or poorly formatted text.
- **SC-003**: Formatted content begins appearing within 500 milliseconds of the first streamed chunk, rather than only after the complete response is received.
- **SC-004**: Response rendering works correctly on screens ranging from 320px to 2560px width, with tables scrollable on narrow screens and no horizontal overflow on the message container.
- **SC-005**: 100% of rendered responses pass XSS sanitization — no injected scripts or HTML from AI output execute in the browser.
- **SC-006**: Copied responses paste with preserved formatting into rich-text editors (Google Docs, Microsoft Word) with headings, lists, and bold text intact.

## Assumptions

- The AI model (GPT-4o) will continue to return well-structured markdown in its responses, as enforced by the existing `ResponseFormatInstructions` system prompt (feature 008).
- The existing SSE streaming infrastructure (backend `Flux<String>` with `[DONE]` marker, frontend `EventSource` parsing) will remain unchanged — this feature focuses on the rendering layer only.
- The existing `marked.js` library is sufficient for markdown parsing; if it proves inadequate for progressive rendering, a compatible alternative may be substituted.
- Users primarily use modern browsers (Chrome 90+, Firefox 90+, Safari 15+, Edge 90+) that support the required CSS and JavaScript features.
- The current chat UI layout (left-aligned assistant messages, right-aligned user messages, max-width 75%) will be preserved — this feature enhances the content rendering within existing message containers.