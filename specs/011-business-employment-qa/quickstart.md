# Quickstart: Business & Employment General Q&A

**Feature**: 011-business-employment-qa
**Date**: 2026-03-29

## What This Feature Does

Restricts the Legal AI Assistant to only respond to questions about **business** and **employment** law topics. All other legal topics (family law, criminal law, immigration, etc.) receive a polite decline message directing users to appropriate resources.

## Files to Modify

| File | Change | Priority |
|------|--------|----------|
| `GeneralLegalAgent.java` | Narrow system prompt to business + employment topics only | P1 |
| `RoutingWorkflow.java` | Add `checkScope()` method for topic classification | P1 |
| `AgentOrchestratorService.java` | Add scope check before agent routing in `streamRequest()` and `processRequest()` | P1 |
| `chat.html` | Update welcome message to show business + employment focus | P1 |
| `LegalResearchAgent.java` | Add scope constraint to system prompt | P2 |
| `DocumentDraftingAgent.java` | Add scope constraint to system prompt | P2 |

## Implementation Steps

### Step 1: Add Scope Check to RoutingWorkflow

Add a `checkScope(String userInput)` method that uses the ChatModel to classify queries as BUSINESS, EMPLOYMENT, or OUT_OF_SCOPE. Create a simple `ScopeResult` record to hold the classification result.

### Step 2: Modify AgentOrchestratorService

In both `streamRequest()` and `processRequestInternal()`, call `checkScope()` before routing. If out-of-scope, return a decline message immediately without invoking any agent.

### Step 3: Update GeneralLegalAgent System Prompt

Replace the broad topic list with business and employment topics only. Add explicit instructions to decline out-of-scope queries.

### Step 4: Update Other Agent Prompts

Add scope constraints to LegalResearchAgent and DocumentDraftingAgent prompts, limiting them to business and employment contexts.

### Step 5: Update Welcome Message

Modify `chat.html` to show business and employment focus instead of the current broad legal topic list.

### Step 6: Write Tests

- Test that business/employment queries get routed and answered correctly
- Test that out-of-scope queries receive decline messages
- Test edge cases (ambiguous queries, cross-domain queries)

## How to Test Locally

```bash
# Start the application
./mvnw spring-boot:run

# Test in-scope query (should get a normal response)
# Open browser → http://localhost:8080
# Ask: "What are my rights if I get terminated?"

# Test out-of-scope query (should get decline message)
# Ask: "How do I file for divorce?"

# Test business query
# Ask: "How do I form an LLC?"
```

## Key Design Decisions

1. **Scope check at routing level** — not per-agent. Centralized enforcement prevents loopholes.
2. **AI-based classification** — not keyword matching. Legal questions are nuanced; keyword filters are too brittle.
3. **No new database changes** — entirely prompt + code logic changes.
4. **Decline messages are streamed** — same SSE format as normal responses for consistent UX.
