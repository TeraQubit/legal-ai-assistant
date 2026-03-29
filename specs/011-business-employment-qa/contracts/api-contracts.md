# API Contracts: Business & Employment General Q&A

**Feature**: 011-business-employment-qa
**Date**: 2026-03-29

## Overview

No new API endpoints are introduced. This feature modifies the **behavior** of existing endpoints, not their contracts. The existing endpoints remain fully backward-compatible — the same request/response shapes apply; only the content of responses changes based on topic scope.

## Existing Endpoints (Behavior Changes Only)

### POST /api/chat/stream

**Current behavior**: Routes any legal query to the appropriate agent and streams the response.

**New behavior**: Adds a scope check before routing. Out-of-scope queries receive a polite decline message streamed back instead of an agent-generated response.

**Request** (unchanged):
```
Content-Type: text/plain
Body: <user question text>
```

**Response** (unchanged format, new content for out-of-scope):
```
Content-Type: text/event-stream

# In-scope query (business/employment): same as before
data: <streamed response chunks>
data: [DONE]

# Out-of-scope query: polite decline message
data: I appreciate your question, but it falls outside my current area of focus...
data: [DONE]
```

### POST /api/chat/route

**Current behavior**: Returns the agent type that would handle a query.

**New behavior**: Returns `GENERAL_LEGAL` for out-of-scope queries (same as before — no route contract change). The scope filtering happens inside the processing flow, not at the route endpoint level.

**Request** (unchanged):
```
Content-Type: text/plain
Body: <user question text>
```

**Response** (unchanged):
```json
{
  "agentType": "GENERAL_LEGAL" | "CONTRACT_ANALYSIS" | "DOCUMENT_DRAFTING" | "LEGAL_RESEARCH"
}
```

## Internal Contracts (Code-Level)

### RoutingWorkflow.checkScope(String userInput)

**New method** added to `RoutingWorkflow`:

```
Input:  String userInput — the user's question
Output: ScopeResult record
        - boolean inScope — true if business or employment topic
        - String category — "BUSINESS", "EMPLOYMENT", or "OUT_OF_SCOPE"
        - String topicHint — detected topic for decline message (e.g., "family law")
```

**Behavior**: Uses the ChatModel to classify the query against defined scope. Returns classification result without routing to an agent.

### AgentOrchestratorService (Modified Flow)

```
streamRequest(sessionId, userInput):
  1. Save user message to memory (unchanged)
  2. NEW: Call routingWorkflow.checkScope(userInput)
  3. IF out-of-scope: Return decline message as Flux<String>
  4. IF in-scope: Continue with existing routing + agent flow (unchanged)
```
