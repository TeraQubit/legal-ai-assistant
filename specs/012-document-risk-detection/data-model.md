# Data Model: Legal Document Risk Detection

**Feature**: 012-document-risk-detection
**Date**: 2026-03-29

## Overview

This feature requires **no new database entities or schema changes**. Risk detection is performed via a new AI agent with a specialized system prompt. The risk report is generated as part of the streamed response and stored in the existing chat memory as an assistant message. All document handling uses the existing `SessionDocument` and `SessionDocumentChunk` models.

## New Code-Level Entities

### AgentType.DOCUMENT_RISK_ANALYSIS (Enum Value)

New enum value added to `AgentType`:

| Attribute    | Value                                |
|-------------|--------------------------------------|
| id          | `"document_risk_analysis"`           |
| displayName | `"Document Risk Analysis Agent"`     |
| description | `"Specializes in detecting and reporting risks in legal documents"` |

### DocumentRiskAnalysisAgent (Spring Component)

New agent class following the existing `AbstractLegalAgent` pattern:

| Attribute      | Description                                          |
|----------------|------------------------------------------------------|
| agentType      | `DOCUMENT_RISK_ANALYSIS`                             |
| systemPrompt   | Comprehensive risk detection prompt with document-type-adaptive criteria |
| chatModel      | Injected `ChatModel` (same as other agents)          |

**System prompt covers**:
- Risk identification across all legal document types
- Severity classification (High/Medium/Low)
- Clause/section referencing
- Impact description and recommendations
- Document type auto-detection with type-specific risk criteria
- Risk summary table generation
- Missing provisions detection
- Legal disclaimer

## Existing Entities (Unchanged)

| Entity | Storage | Usage in This Feature |
|--------|---------|----------------------|
| SessionDocument | In-memory (SessionDocumentStore) | Uploaded document content is retrieved via memory pipeline |
| SessionDocumentChunk | In-memory (SessionDocumentStore) | Semantic search for relevant document sections |
| ChatMessage | PostgreSQL (via ChatMemory) | Risk report stored as assistant message |
| AgentType | Enum (code) | New value added: DOCUMENT_RISK_ANALYSIS |

## Data Flow

```
User uploads document → SessionDocumentIngestionService (existing)
    → Text extraction, chunking, embedding (existing)
    → Stored in SessionDocumentStore (existing)

User asks "What are the risks?" → ChatController (existing)
    → AgentOrchestratorService (existing)
    → RoutingWorkflow.route() → DOCUMENT_RISK_ANALYSIS (new routing)
    → MemoryManager injects document context (existing)
    → DocumentRiskAnalysisAgent.processStream() (new agent)
    → Structured risk report streamed back (new output format)
    → Report saved to ChatMemory (existing)
```
