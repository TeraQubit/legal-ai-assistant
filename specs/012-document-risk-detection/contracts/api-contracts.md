# API Contracts: Legal Document Risk Detection

**Feature**: 012-document-risk-detection
**Date**: 2026-03-29

## Overview

No new API endpoints are introduced. This feature modifies the **behavior** of the existing chat streaming endpoint. When a user's message is classified as a risk analysis request, it routes to the new `DocumentRiskAnalysisAgent` instead of the default `GENERAL_LEGAL` agent. The response format (SSE stream) remains the same — only the content changes to a structured risk report.

## Existing Endpoints (Behavior Changes Only)

### POST /api/chat/stream

**Current behavior**: Routes queries to one of 4 agent types (GENERAL_LEGAL, CONTRACT_ANALYSIS, DOCUMENT_DRAFTING, LEGAL_RESEARCH).

**New behavior**: Routes queries to one of **5** agent types — the existing 4 plus `DOCUMENT_RISK_ANALYSIS`. Risk-related queries (especially those referencing uploaded documents) are routed to the new agent.

**Request** (unchanged):
```
Content-Type: text/plain
Body: <user question text>
```

**Response** (unchanged format, new content for risk analysis):
```
Content-Type: text/event-stream

# Risk analysis query: structured risk report
data: ## 📋 Document Risk Analysis\n\n**Document**: contract.pdf...
data: ...
data: [DONE]
```

### POST /api/chat/route

**Current behavior**: Returns one of 4 agent types.

**New behavior**: Can also return `DOCUMENT_RISK_ANALYSIS`.

**Response** (expanded):
```json
{
  "agentType": "GENERAL_LEGAL" | "CONTRACT_ANALYSIS" | "DOCUMENT_DRAFTING" | "LEGAL_RESEARCH" | "DOCUMENT_RISK_ANALYSIS"
}
```

## Internal Contracts (Code-Level)

### AgentType Enum (Modified)

```java
// New enum value
DOCUMENT_RISK_ANALYSIS("document_risk_analysis", "Document Risk Analysis Agent",
    "Specializes in detecting and reporting risks in legal documents")
```

### RoutingWorkflow.ROUTING_SYSTEM_PROMPT (Modified)

New routing category added:
```
5. DOCUMENT_RISK_ANALYSIS - For requests to identify, detect, or assess risks in
   legal documents. Includes risk reports, risk summaries, red flag detection, and
   analysis of potential issues or concerns in uploaded documents or pasted legal text.
   Keywords: risk, risks, risk analysis, risk assessment, detect risks, identify risks,
   flag risks, red flags, potential issues, concerns, risky clauses, risk report
```

### DocumentRiskAnalysisAgent (New)

```
Input:  String userInput + List<Message> conversationHistory (includes document context)
Output: Flux<String> — streamed structured risk report in markdown format

System prompt instructs:
- Auto-detect document type from content
- Apply type-appropriate risk criteria
- Output structured format: summary table + detailed risks + missing provisions
- Include severity, clause reference, impact, recommendation for each risk
- Include legal disclaimer
```
