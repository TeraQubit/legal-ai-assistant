# Data Model: Response Rendering

**Feature**: 009-response-rendering
**Date**: 2026-02-10

## Overview

This feature is frontend-only — no new database entities or backend models are required. The data model describes the in-memory structures used by the JavaScript rendering pipeline.

## Client-Side Data Structures

### ChatMessage (enhanced)

Represents a single message in the conversation, extended to track both raw and rendered content.

| Field             | Type    | Description                                                       |
| ----------------- | ------- | ----------------------------------------------------------------- |
| `role`            | string  | `"user"` or `"assistant"`                                         |
| `rawContent`      | string  | Original markdown text from the AI (used for copy-as-markdown)    |
| `renderedContent` | string  | Sanitized HTML produced by markdown parser (used for display)     |
| `timestamp`       | number  | Unix timestamp of message creation                                |
| `isStreaming`      | boolean | Whether the message is currently being streamed (not yet finalized) |

**Notes**:
- `rawContent` is stored in `localStorage` for conversation history persistence (existing behavior).
- `renderedContent` is NOT persisted — it is re-generated from `rawContent` when loading history.
- `isStreaming` is transient and only used during active SSE reception.

### RenderState (new, transient)

Tracks the state of the progressive rendering pipeline during streaming.

| Field              | Type    | Description                                                     |
| ------------------ | ------- | --------------------------------------------------------------- |
| `accumulatedText`  | string  | Full markdown text received so far                              |
| `lastRenderLength` | number  | Length of text at last render pass (used to detect new content)  |
| `renderTimer`      | number  | ID of the debounce timer (setTimeout ID)                        |
| `isUserScrolled`   | boolean | Whether the user has scrolled away from the bottom              |

**Notes**:
- This is a transient in-memory object, created when a new assistant message stream begins and discarded on `[DONE]`.
- `isUserScrolled` is determined by checking if the scroll position is within 100px of the bottom.

## Relationships

```text
ChatApp (1) ──has──▶ (N) ChatMessage
ChatApp (1) ──has──▶ (0..1) RenderState  [only during active streaming]
```

## No Backend Changes

- No new REST endpoints
- No new database tables or columns
- No changes to the SSE streaming protocol
- No changes to `ChatController`, `AgentOrchestratorService`, or agent implementations
