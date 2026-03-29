# Quickstart: Legal Document Risk Detection

**Feature**: 012-document-risk-detection
**Date**: 2026-03-29

## What This Feature Does

Adds a dedicated Document Risk Analysis agent that detects and reports risks in any uploaded legal document. The agent produces a structured risk report with severity ratings, clause references, impact descriptions, recommendations, and a summary table. Works for contracts, policies, handbooks, terms of service, compliance filings, and any other business/employment legal document.

## Files to Modify

| File | Change | Priority |
|------|--------|----------|
| `AgentType.java` | Add `DOCUMENT_RISK_ANALYSIS` enum value | P1 |
| `DocumentRiskAnalysisAgent.java` | NEW: Risk detection agent with comprehensive system prompt | P1 |
| `RoutingWorkflow.java` | Add DOCUMENT_RISK_ANALYSIS to routing prompt | P1 |
| `ResponseFormatInstructions.java` | Add risk report formatting for new agent type | P1 |
| `chat.html` | Update welcome message to mention risk analysis | P2 |

## Implementation Steps

### Step 1: Add Agent Type

Add `DOCUMENT_RISK_ANALYSIS` to the `AgentType` enum with id `"document_risk_analysis"`, display name `"Document Risk Analysis Agent"`, and description `"Specializes in detecting and reporting risks in legal documents"`.

### Step 2: Create DocumentRiskAnalysisAgent

Create a new agent class extending `AbstractLegalAgent`. The system prompt should:
- Instruct the model to auto-detect the document type
- Define risk categories per document type
- Specify the structured output format (summary table + detailed risks)
- Include instructions for severity classification, clause referencing, impact descriptions, and recommendations
- Handle both uploaded documents (via memory context) and pasted text
- Include the legal disclaimer

### Step 3: Update Routing

Add the new agent to `RoutingWorkflow.ROUTING_SYSTEM_PROMPT` with risk-related keywords. Also update `SCOPE_CHECK_SYSTEM_PROMPT` to recognize risk analysis as in-scope for business/employment documents.

### Step 4: Add Format Instructions

Add risk report formatting instructions to `ResponseFormatInstructions.getFormatInstructions()` for the `DOCUMENT_RISK_ANALYSIS` agent type.

### Step 5: Update Welcome Message

Add "Risk Analysis" to the welcome message capabilities in `chat.html`.

## How to Test Locally

```bash
# Start the application
./mvnw spring-boot:run

# Open browser → http://localhost:8080

# Test 1: Upload a PDF contract and ask for risks
# Upload a contract file → Ask: "What are the risks in this document?"
# Expected: Structured risk report with summary + detailed risks

# Test 2: Pasted text risk analysis
# Paste a contract clause → Ask: "What are the risks here?"
# Expected: Risk analysis of the pasted text

# Test 3: Different document type
# Upload an employee handbook → Ask: "Identify risks in this handbook"
# Expected: Handbook-specific risk analysis (policy gaps, compliance issues)

# Test 4: Follow-up question
# After a risk analysis → Ask: "Tell me more about risk #1"
# Expected: Detailed explanation of that specific risk

# Test 5: Verify existing contract analysis still works
# Upload a contract → Ask: "Review this contract"
# Expected: Regular contract analysis (NOT risk report) via ContractAnalysisAgent
```

## Key Design Decisions

1. **New agent, not extended ContractAnalysisAgent** — separation of concerns; different analysis modes
2. **Leverages existing document memory pipeline** — no changes to upload/extraction/injection
3. **AI-based document type detection** — the agent detects the type from content, not metadata
4. **Structured markdown output** — summary table + detailed risks; renders well in existing frontend
5. **Routing by intent** — "risks" → risk agent; "review contract" → contract agent
