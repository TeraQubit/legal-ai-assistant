# Research: Contract Analysis Engine

**Feature Branch**: `002-contract-analysis-engine`
**Date**: 2026-01-27

## Overview

This document consolidates research findings for implementing the Contract Analysis Engine. All technical decisions are resolved and ready for implementation.

---

## 1. Clause Extraction Approach

### Decision
LLM-based extraction with structured output using Spring AI's function calling capabilities.

### Rationale
- **Existing infrastructure**: Spring AI 1.1.0 already configured with GPT-4o, Claude, and Gemini
- **Structured output**: Spring AI supports `@Description` annotations and `BeanOutputConverter` for type-safe responses
- **Legal language understanding**: LLMs excel at identifying clause boundaries and understanding legal terminology
- **No training required**: Leverages pre-trained models, avoiding ML pipeline complexity

### Implementation Pattern
```java
@Service
public class ClauseExtractionEngine {
    private final ChatClient chatClient;

    public List<Clause> extractClauses(String contractText) {
        return chatClient.prompt()
            .user(buildExtractionPrompt(contractText))
            .call()
            .entity(new ParameterizedTypeReference<List<Clause>>() {});
    }
}
```

### Alternatives Rejected
| Alternative | Rejection Reason |
|-------------|-----------------|
| Rule-based NLP (spaCy, Stanford NLP) | Too rigid for varied contract formats; high maintenance |
| Fine-tuned BERT/Legal-BERT | Requires labeled training data and ML infrastructure |
| Third-party legal AI APIs (Kira, Luminance) | Vendor lock-in, data privacy concerns, cost |

---

## 2. Risk Scoring Algorithm

### Decision
Weighted scoring system combining pattern-based risk detection with LLM-assessed contextual factors.

### Scoring Formula
```
clause_risk_score = base_risk(clause_type) × content_multiplier × context_modifier

where:
- base_risk: Default risk weight per clause type (0-30)
- content_multiplier: LLM-assessed risk factors (0.5-2.0)
- context_modifier: Adjustments for missing protections, unusual terms (0.8-1.5)

overall_contract_risk = Σ(clause_risk_score × clause_weight) / Σ(clause_weight)
                       + missing_clause_penalties
```

### Risk Severity Mapping
| Score Range | Severity | Description |
|-------------|----------|-------------|
| 0-25 | Low | Standard terms, minimal concerns |
| 26-50 | Medium | Some non-standard terms, review recommended |
| 51-75 | High | Significant concerns, legal review required |
| 76-100 | Critical | Serious risks, negotiation strongly advised |

### Base Risk Weights by Clause Type
| Clause Type | Base Risk | Rationale |
|-------------|-----------|-----------|
| LIABILITY (unlimited) | 30 | High financial exposure |
| INDEMNITY (one-sided) | 25 | Unfair risk allocation |
| TERMINATION (at-will) | 20 | Business continuity risk |
| CONFIDENTIALITY | 10 | Standard, usually balanced |
| GOVERNING_LAW | 15 | Jurisdiction impact |
| FORCE_MAJEURE | 10 | Standard protective clause |

### Alternatives Rejected
| Alternative | Rejection Reason |
|-------------|-----------------|
| Pure ML classifier | Requires large labeled dataset; black-box decisions |
| Static rule-based | Misses contextual nuances; false positives/negatives |
| External risk APIs | Data privacy; no control over scoring logic |

---

## 3. Metadata Extraction Strategy

### Decision
LLM-based named entity extraction with structured JSON output.

### Extracted Metadata Fields
| Field | Type | Extraction Method |
|-------|------|-------------------|
| parties | List<Party> | NER for organization/person names |
| effectiveDate | LocalDate | Pattern matching + context |
| expirationDate | LocalDate | Pattern matching + context |
| renewalTerms | String | Contextual extraction |
| monetaryValues | List<MonetaryValue> | Currency pattern + context |
| noticePeriods | List<String> | Duration pattern + context |

### Extraction Prompt Template
```text
Extract the following metadata from this contract:
1. All parties (name, role: FIRST_PARTY/SECOND_PARTY/OTHER)
2. Effective date (when contract becomes active)
3. Expiration date (when contract ends)
4. Renewal terms (auto-renewal, notice period for termination)
5. All monetary values with context (amount, currency, purpose)
6. Notice periods for various obligations

Return as structured JSON matching the ContractMetadata schema.
```

---

## 4. Contract Comparison Engine

### Decision
Text-based diff using java-diff-utils with LLM semantic overlay for risk assessment.

### Technology Stack
- **Diff Library**: `io.github.java-diff-utils:java-diff-utils:4.12`
- **Comparison Output**: Side-by-side view data structure
- **Change Classification**: ADDITION, DELETION, MODIFICATION
- **Risk Assessment**: LLM analysis of change significance

### Comparison Algorithm
1. Normalize both documents (whitespace, formatting)
2. Generate line-by-line diff using Myers algorithm
3. Group changes into logical change blocks
4. For each change block:
   - Classify as ADDITION/DELETION/MODIFICATION
   - Identify affected clause type (if any)
   - LLM assessment of risk impact (FAVORABLE/UNFAVORABLE/NEUTRAL)

### Output Structure
```java
public record ComparisonResult(
    String documentAId,
    String documentBId,
    List<DocumentDifference> differences,
    ComparisonSummary summary
) {}

public record DocumentDifference(
    int lineNumberA,
    int lineNumberB,
    DifferenceType type,
    String originalText,
    String modifiedText,
    ClauseType affectedClause,
    RiskImpact riskImpact,
    String riskExplanation
) {}
```

---

## 5. Async Processing Architecture

### Decision
In-memory job queue using `ConcurrentHashMap` with `CompletableFuture` for async execution.

### Architecture
```
┌─────────────────────────────────────────────────────────────┐
│                    Client Request                            │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│              ContractAnalysisController                      │
│  POST /api/contracts/{id}/analyze                           │
│  Returns: { jobId: "uuid", status: "PENDING" }              │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│            ContractAnalysisJobService                        │
│  - Creates AnalysisJob (PENDING)                            │
│  - Stores in ConcurrentHashMap<jobId, AnalysisJob>          │
│  - Submits to ExecutorService                               │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│           CompletableFuture.supplyAsync()                    │
│  - Updates status: IN_PROGRESS                              │
│  - Runs analysis pipeline                                   │
│  - Updates status: COMPLETED/FAILED                         │
│  - Stores results in job                                    │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                    Status Polling                            │
│  GET /api/contracts/analysis/{jobId}/status                 │
│  Returns: { status, progress, stageResults }                │
└─────────────────────────────────────────────────────────────┘
```

### Job States
| State | Description |
|-------|-------------|
| PENDING | Job created, queued for processing |
| IN_PROGRESS | Analysis running |
| COMPLETED | All stages successful |
| PARTIALLY_COMPLETED | Some stages failed, partial results available |
| FAILED | All stages failed |

### Configuration
```properties
contract.analysis.thread-pool-size=10
contract.analysis.job-timeout-minutes=5
contract.analysis.cleanup-interval-minutes=30
```

---

## 6. Clause Type Taxonomy

### Decision
20 predefined clause types in extensible enum with display names and risk categories.

### ClauseType Enum
```java
public enum ClauseType {
    TERMINATION("Termination", RiskCategory.BUSINESS_CONTINUITY),
    LIABILITY("Liability", RiskCategory.FINANCIAL),
    INDEMNITY("Indemnity", RiskCategory.FINANCIAL),
    CONFIDENTIALITY("Confidentiality", RiskCategory.INFORMATION),
    PAYMENT_TERMS("Payment Terms", RiskCategory.FINANCIAL),
    GOVERNING_LAW("Governing Law", RiskCategory.LEGAL),
    DISPUTE_RESOLUTION("Dispute Resolution", RiskCategory.LEGAL),
    FORCE_MAJEURE("Force Majeure", RiskCategory.BUSINESS_CONTINUITY),
    ASSIGNMENT("Assignment", RiskCategory.OPERATIONAL),
    WARRANTY("Warranty", RiskCategory.QUALITY),
    INTELLECTUAL_PROPERTY("Intellectual Property", RiskCategory.INFORMATION),
    NON_COMPETE("Non-Compete", RiskCategory.OPERATIONAL),
    NON_SOLICITATION("Non-Solicitation", RiskCategory.OPERATIONAL),
    DATA_PROTECTION("Data Protection", RiskCategory.COMPLIANCE),
    INSURANCE("Insurance", RiskCategory.FINANCIAL),
    REPRESENTATIONS("Representations & Warranties", RiskCategory.QUALITY),
    NOTICE("Notice", RiskCategory.OPERATIONAL),
    AMENDMENT("Amendment", RiskCategory.OPERATIONAL),
    ENTIRE_AGREEMENT("Entire Agreement", RiskCategory.LEGAL),
    SEVERABILITY("Severability", RiskCategory.LEGAL);

    private final String displayName;
    private final RiskCategory riskCategory;
}
```

### Risk Categories
- **FINANCIAL**: Direct monetary impact
- **LEGAL**: Jurisdictional and legal exposure
- **OPERATIONAL**: Business operations impact
- **INFORMATION**: Data and IP protection
- **COMPLIANCE**: Regulatory requirements
- **BUSINESS_CONTINUITY**: Long-term relationship stability
- **QUALITY**: Product/service standards

---

## 7. Integration with Existing Systems

### Document Processing Integration
Reuse existing `SessionDocumentStore` and `SessionDocumentIngestionService`:
```java
@Service
public class ContractAnalysisService {
    private final SessionDocumentStore documentStore;

    public AnalysisJob analyzeContract(String sessionId, String documentId) {
        SessionDocument doc = documentStore.getDocument(sessionId, documentId)
            .orElseThrow(() -> new DocumentNotFoundException(documentId));
        // Proceed with analysis using doc.getExtractedText()
    }
}
```

### Authentication Integration
Leverage existing Spring Security context:
```java
@RestController
@RequestMapping("/api/contracts")
public class ContractAnalysisController {

    @PostMapping("/{documentId}/analyze")
    public ResponseEntity<AnalysisJobResponse> analyzeContract(
            @PathVariable String documentId,
            @AuthenticationPrincipal UserDetails user,
            HttpSession session) {
        String sessionId = session.getId();
        // User-scoped, session-scoped analysis
    }
}
```

### AI Model Integration
Use existing ChatModel beans:
```java
@Configuration
public class ContractAnalysisConfig {

    @Bean
    public ClauseExtractionEngine clauseExtractionEngine(
            @Qualifier("openAiChatModel") ChatModel chatModel) {
        return new ClauseExtractionEngine(chatModel);
    }
}
```

---

## 8. Performance Considerations

### Token Optimization
| Document Size | Strategy |
|--------------|----------|
| < 20 pages | Single LLM call per stage |
| 20-50 pages | Chunked processing, parallel calls |
| 50-200 pages | Hierarchical summarization + targeted extraction |

### Caching Strategy
- Cache clause type detection prompts
- Cache risk weight configurations
- Cache common contract templates for comparison

### Parallel Processing
```java
public AnalysisResult analyze(String contractText) {
    CompletableFuture<List<Clause>> clausesFuture =
        CompletableFuture.supplyAsync(() -> extractClauses(contractText));
    CompletableFuture<ContractMetadata> metadataFuture =
        CompletableFuture.supplyAsync(() -> extractMetadata(contractText));

    // Wait for both, then proceed with risk scoring
    return CompletableFuture.allOf(clausesFuture, metadataFuture)
        .thenApply(v -> buildResult(clausesFuture.join(), metadataFuture.join()))
        .join();
}
```

---

## Summary

All technical decisions have been made and documented. The implementation will:

1. Use LLM-based extraction via Spring AI for all analysis tasks
2. Implement weighted risk scoring with configurable parameters
3. Process contracts asynchronously with job tracking
4. Store results in session-scoped memory
5. Integrate with existing document processing and authentication systems
6. Support contracts up to 200 pages with chunked processing strategies
