# Implementation Plan: Contract Analysis Engine

**Branch**: `002-contract-analysis-engine` | **Date**: 2026-01-27 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/002-contract-analysis-engine/spec.md`

## Summary

Implement a comprehensive Contract Analysis Engine that extracts clauses from legal contracts, calculates risk scores, extracts metadata (parties, dates, monetary values), compares contract versions, and generates AI-powered insights. The engine will integrate with the existing Spring AI agent infrastructure, leveraging the established document processing pipeline and vector database for clause classification.

## Technical Context

**Language/Version**: Java 25
**Primary Dependencies**: Spring Boot 3.5.9, Spring AI 1.1.0, PostgreSQL, pgvector
**Storage**: PostgreSQL with pgvector for embeddings, session-scoped in-memory storage for analysis results
**Testing**: JUnit 5, Mockito, Testcontainers (PostgreSQL)
**Target Platform**: Linux server (Docker/Kubernetes ready)
**Project Type**: Backend services extending existing Spring Boot application
**Performance Goals**: Full analysis within 2 minutes for 50-page contracts, 500ms API response for status/retrieval
**Constraints**: 50 concurrent users, 200-page max contract size, English only
**Scale/Scope**: Session-scoped results, async processing with polling

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The constitution file contains template placeholders and no enforced principles. Therefore, no constitution violations exist for this implementation plan. The design follows standard Spring Boot patterns already established in the codebase.

## Project Structure

### Documentation (this feature)

```text
specs/002-contract-analysis-engine/
├── plan.md              # This file
├── research.md          # Phase 0 output - technology decisions
├── data-model.md        # Phase 1 output - entity design
├── quickstart.md        # Phase 1 output - development guide
├── contracts/           # Phase 1 output - API specifications
│   ├── analysis-api.yaml
│   └── comparison-api.yaml
└── tasks.md             # Phase 2 output (/speckit.tasks command)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── agent/impl/
│   └── ContractAnalysisAgentV2.java    # Enhanced contract analysis agent
├── analysis/                            # NEW: Contract analysis module
│   ├── engine/
│   │   ├── ClauseExtractionEngine.java
│   │   ├── RiskScoringEngine.java
│   │   ├── MetadataExtractionEngine.java
│   │   ├── ContractComparisonEngine.java
│   │   └── InsightGenerationEngine.java
│   ├── model/
│   │   ├── Clause.java
│   │   ├── ClauseType.java
│   │   ├── RiskAssessment.java
│   │   ├── RiskItem.java
│   │   ├── RiskSeverity.java
│   │   ├── ContractMetadata.java
│   │   ├── Party.java
│   │   ├── MonetaryValue.java
│   │   ├── ComparisonResult.java
│   │   ├── DocumentDifference.java
│   │   ├── ContractInsight.java
│   │   ├── AnalysisJob.java
│   │   └── AnalysisStatus.java
│   └── service/
│       ├── ContractAnalysisService.java      # Main orchestration
│       ├── ContractAnalysisJobService.java   # Async job management
│       └── ClauseClassificationService.java  # Vector-based classification
├── controller/
│   └── ContractAnalysisController.java       # REST API endpoints
└── config/
    └── ContractAnalysisConfig.java           # Configuration properties

src/test/java/com/advansys/legal_ai_assistant/
├── analysis/
│   ├── engine/
│   │   ├── ClauseExtractionEngineTest.java
│   │   ├── RiskScoringEngineTest.java
│   │   ├── MetadataExtractionEngineTest.java
│   │   ├── ContractComparisonEngineTest.java
│   │   └── InsightGenerationEngineTest.java
│   └── service/
│       ├── ContractAnalysisServiceTest.java
│       └── ContractAnalysisJobServiceTest.java
├── controller/
│   └── ContractAnalysisControllerTest.java
└── integration/
    └── ContractAnalysisIntegrationTest.java
```

**Structure Decision**: Extends the existing Spring Boot backend with a new `analysis` package containing engines for each analysis capability. Follows established patterns: service layer orchestration, model DTOs, and controller endpoints. Tests mirror the source structure.

## Complexity Tracking

> No constitution violations to justify.

## Phase 0: Research Findings

### Decision 1: Clause Extraction Approach

**Decision**: LLM-based extraction with structured output using Spring AI's function calling

**Rationale**:
- Existing Spring AI infrastructure already supports GPT-4o and Claude with structured output
- LLMs excel at understanding legal language nuances and context
- No need for training ML models - leverage existing AI providers
- Structured output ensures consistent JSON responses

**Alternatives considered**:
- Rule-based NLP (rejected: too rigid, poor accuracy on varied contract formats)
- Fine-tuned BERT models (rejected: requires training infrastructure, slower iteration)
- Third-party legal AI APIs (rejected: vendor lock-in, data privacy concerns)

### Decision 2: Risk Scoring Algorithm

**Decision**: Weighted scoring system with LLM-assessed risk factors

**Rationale**:
- Configurable weights allow tuning based on user feedback
- LLM provides contextual risk explanations
- Combination approach: pattern matching for known risks + LLM for nuanced assessment
- Severity levels (Critical/High/Medium/Low) map to score thresholds

**Scoring Formula**:
```
clause_risk = base_risk(clause_type) × content_risk_factor × modifier
overall_risk = weighted_average(clause_risks) adjusted by missing_clause_penalties
```

**Alternatives considered**:
- Pure ML classifier (rejected: requires labeled training data)
- Static rule-based scoring (rejected: misses contextual nuances)

### Decision 3: Contract Comparison Engine

**Decision**: Text-based diff with semantic analysis overlay

**Rationale**:
- Java-diff-utils library for accurate text differencing
- LLM semantic analysis for risk impact assessment of changes
- Side-by-side data structure supports frontend rendering
- Handles clause-level and document-level comparisons

**Alternatives considered**:
- Pure semantic comparison (rejected: misses small but important textual changes)
- Character-level diff only (rejected: no legal significance context)

### Decision 4: Async Processing Architecture

**Decision**: In-memory job queue with CompletableFuture, session-scoped results

**Rationale**:
- Aligns with existing session-scoped document storage pattern
- CompletableFuture provides built-in async support in Java
- No external queue dependency (Redis/RabbitMQ) for MVP
- Status polling via REST endpoint per spec requirements

**Alternatives considered**:
- Spring @Async with ThreadPoolExecutor (simpler but less control)
- Redis-backed queue (rejected: adds infrastructure complexity for MVP)

### Decision 5: Clause Type Taxonomy

**Decision**: 20 predefined clause types with extensible enum

**Clause Types**:
1. TERMINATION
2. LIABILITY
3. INDEMNITY
4. CONFIDENTIALITY
5. PAYMENT_TERMS
6. GOVERNING_LAW
7. DISPUTE_RESOLUTION
8. FORCE_MAJEURE
9. ASSIGNMENT
10. WARRANTY
11. INTELLECTUAL_PROPERTY
12. NON_COMPETE
13. NON_SOLICITATION
14. DATA_PROTECTION
15. INSURANCE
16. REPRESENTATIONS
17. NOTICE
18. AMENDMENT
19. ENTIRE_AGREEMENT
20. SEVERABILITY

**Rationale**: Covers most common commercial contract clauses. Enum allows compile-time safety and easy extension.

## Phase 1: Design Artifacts

### Data Model

See [data-model.md](./data-model.md) for complete entity specifications.

### API Contracts

See [contracts/](./contracts/) directory for OpenAPI specifications:
- `analysis-api.yaml` - Contract analysis endpoints
- `comparison-api.yaml` - Contract comparison endpoints

### Quickstart Guide

See [quickstart.md](./quickstart.md) for development setup and testing guide.

## Key Integration Points

1. **Document Processing**: Reuse `SessionDocumentIngestionService` and `SessionDocumentStore`
2. **AI Models**: Leverage existing `ChatModel` beans (GPT-4o, Claude)
3. **Vector Database**: Use `VectorStore` for clause similarity matching
4. **Authentication**: Integrate with existing Spring Security session management
5. **Memory System**: Access `SessionDocumentMemoryProvider` for contract context

## Risk Mitigation

| Risk | Mitigation |
|------|------------|
| LLM response latency | Parallel clause processing, caching of common patterns |
| Token limits for large contracts | Chunked processing with context preservation |
| Classification accuracy | Confidence scores, human review flagging for low confidence |
| Session storage limits | Configurable retention, cleanup on session end |

## Next Steps

Run `/speckit.tasks` to generate the implementation task breakdown.
