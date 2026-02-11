# Data Model: Markdown Response Rendering

**Feature**: 010-markdown-rendering
**Date**: 2026-02-11

## Overview

This feature introduces no new data entities. It operates entirely on existing in-memory and DOM-based data structures within the frontend.

## Existing Data Structures (no changes)

### RenderState (in-memory, per streaming response)

| Field             | Type    | Description                                      |
|-------------------|---------|--------------------------------------------------|
| accumulatedText   | string  | Raw markdown text accumulated from SSE chunks    |
| lastRenderLength  | number  | Length of text at last render (for change detect) |
| renderTimer       | number  | Debounce timer ID (100ms)                        |
| isUserScrolled    | boolean | Whether user has scrolled up from bottom         |

### Message DOM Element (per message)

| Attribute              | Type   | Description                                    |
|------------------------|--------|------------------------------------------------|
| dataset.raw            | string | Original raw markdown (for copy functionality) |
| innerHTML              | string | Rendered and sanitized HTML                    |

### Conversation History (localStorage)

| Field     | Type   | Description                          |
|-----------|--------|--------------------------------------|
| type      | string | "user" or "assistant"                |
| content   | string | Raw markdown text (for assistant)    |
| timestamp | string | HH:MM formatted time                |

## Storage

No new storage requirements. Existing localStorage pattern is preserved.
