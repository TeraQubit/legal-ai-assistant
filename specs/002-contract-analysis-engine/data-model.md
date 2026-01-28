# Data Model: Contract Analysis Engine

**Feature Branch**: `002-contract-analysis-engine`
**Date**: 2026-01-27

## Overview

This document defines the data entities, relationships, and validation rules for the Contract Analysis Engine. All entities are session-scoped and stored in memory, aligning with the existing document storage pattern.

---

## Entity Relationship Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              AnalysisJob                                     │
│  - id: UUID                                                                 │
│  - sessionId: String                                                        │
│  - documentId: String                                                       │
│  - status: AnalysisStatus                                                   │
│  - createdAt: Instant                                                       │
│  - completedAt: Instant                                                     │
│  - stageResults: Map<AnalysisStage, StageResult>                           │
└─────────────────────────────────────────────────────────────────────────────┘
                                      │
                                      │ contains
                                      ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                            AnalysisResult                                    │
│  - clauses: List<Clause>                                                    │
│  - riskAssessment: RiskAssessment                                           │
│  - metadata: ContractMetadata                                               │
│  - insight: ContractInsight                                                 │
└─────────────────────────────────────────────────────────────────────────────┘
         │                    │                    │                    │
         ▼                    ▼                    ▼                    ▼
    ┌─────────┐      ┌──────────────┐     ┌──────────────┐     ┌─────────────┐
    │ Clause  │      │RiskAssessment│     │ContractMeta- │     │ContractIn-  │
    │         │      │              │     │data          │     │sight        │
    └─────────┘      └──────────────┘     └──────────────┘     └─────────────┘
         │                    │                    │
         │                    │                    │
         ▼                    ▼                    ▼
    ┌─────────┐      ┌──────────────┐     ┌──────────────┐
    │ClauseTyp│      │  RiskItem    │     │    Party     │
    │(enum)   │      │              │     │MonetaryValue │
    └─────────┘      └──────────────┘     └──────────────┘
```

---

## Core Entities

### AnalysisJob

Represents an asynchronous contract analysis request.

| Field | Type | Description | Validation |
|-------|------|-------------|------------|
| id | UUID | Unique job identifier | Required, auto-generated |
| sessionId | String | User session identifier | Required |
| documentId | String | Reference to SessionDocument | Required |
| userId | String | Authenticated user ID | Required |
| status | AnalysisStatus | Current job state | Required |
| createdAt | Instant | Job creation timestamp | Required, auto-set |
| startedAt | Instant | Processing start time | Set when IN_PROGRESS |
| completedAt | Instant | Processing end time | Set when terminal state |
| stageResults | Map<AnalysisStage, StageResult> | Per-stage outcomes | Populated during processing |
| result | AnalysisResult | Final analysis output | Set on completion |
| errorMessage | String | Error details if failed | Optional |

**State Transitions:**
```
PENDING → IN_PROGRESS → COMPLETED
                     → PARTIALLY_COMPLETED
                     → FAILED
```

### AnalysisStatus (Enum)

| Value | Description |
|-------|-------------|
| PENDING | Job queued, awaiting processing |
| IN_PROGRESS | Analysis running |
| COMPLETED | All stages successful |
| PARTIALLY_COMPLETED | Some stages succeeded, others failed |
| FAILED | All stages failed or critical error |

### AnalysisStage (Enum)

| Value | Description | Order |
|-------|-------------|-------|
| CLAUSE_EXTRACTION | Identifying and categorizing clauses | 1 |
| RISK_SCORING | Calculating risk scores | 2 |
| METADATA_EXTRACTION | Extracting parties, dates, values | 3 |
| INSIGHT_GENERATION | Creating summary and recommendations | 4 |

### StageResult

| Field | Type | Description |
|-------|------|-------------|
| stage | AnalysisStage | Which stage |
| status | StageStatus | SUCCESS, FAILED, SKIPPED |
| startedAt | Instant | Stage start time |
| completedAt | Instant | Stage end time |
| durationMs | Long | Processing duration |
| errorMessage | String | Error if failed |

---

## Clause Extraction Entities

### Clause

Represents an extracted contract clause.

| Field | Type | Description | Validation |
|-------|------|-------------|------------|
| id | UUID | Unique clause identifier | Required, auto-generated |
| type | ClauseType | Categorization of clause | Required |
| text | String | Full clause text content | Required, max 50000 chars |
| startPosition | Integer | Character offset in document | Required, >= 0 |
| endPosition | Integer | End character offset | Required, > startPosition |
| pageNumber | Integer | Page where clause appears | Optional |
| confidence | ConfidenceLevel | Classification confidence | Required |
| subClauses | List<Clause> | Nested sub-clauses | Optional |

### ClauseType (Enum)

| Value | Display Name | Risk Category | Base Risk Weight |
|-------|--------------|---------------|------------------|
| TERMINATION | Termination | BUSINESS_CONTINUITY | 15 |
| LIABILITY | Liability | FINANCIAL | 25 |
| INDEMNITY | Indemnity | FINANCIAL | 25 |
| CONFIDENTIALITY | Confidentiality | INFORMATION | 10 |
| PAYMENT_TERMS | Payment Terms | FINANCIAL | 15 |
| GOVERNING_LAW | Governing Law | LEGAL | 15 |
| DISPUTE_RESOLUTION | Dispute Resolution | LEGAL | 15 |
| FORCE_MAJEURE | Force Majeure | BUSINESS_CONTINUITY | 10 |
| ASSIGNMENT | Assignment | OPERATIONAL | 10 |
| WARRANTY | Warranty | QUALITY | 15 |
| INTELLECTUAL_PROPERTY | Intellectual Property | INFORMATION | 20 |
| NON_COMPETE | Non-Compete | OPERATIONAL | 15 |
| NON_SOLICITATION | Non-Solicitation | OPERATIONAL | 10 |
| DATA_PROTECTION | Data Protection | COMPLIANCE | 20 |
| INSURANCE | Insurance | FINANCIAL | 15 |
| REPRESENTATIONS | Representations & Warranties | QUALITY | 15 |
| NOTICE | Notice | OPERATIONAL | 5 |
| AMENDMENT | Amendment | OPERATIONAL | 5 |
| ENTIRE_AGREEMENT | Entire Agreement | LEGAL | 5 |
| SEVERABILITY | Severability | LEGAL | 5 |

### ConfidenceLevel (Enum)

| Value | Score Range | Description |
|-------|-------------|-------------|
| HIGH | 0.85-1.0 | Strong classification confidence |
| MEDIUM | 0.60-0.84 | Moderate confidence, review optional |
| LOW | 0.0-0.59 | Low confidence, human review recommended |

---

## Risk Scoring Entities

### RiskAssessment

Container for all risk-related analysis.

| Field | Type | Description |
|-------|------|-------------|
| overallScore | Integer | 0-100 overall risk score |
| overallSeverity | RiskSeverity | Derived from overall score |
| clauseRisks | List<ClauseRisk> | Per-clause risk details |
| riskItems | List<RiskItem> | Individual risk findings |
| missingProtections | List<String> | Expected clauses not found |
| summary | String | Natural language risk summary |

### ClauseRisk

Risk assessment for a specific clause.

| Field | Type | Description |
|-------|------|-------------|
| clauseId | UUID | Reference to Clause |
| clauseType | ClauseType | Type of clause |
| riskScore | Integer | 0-100 score for this clause |
| severity | RiskSeverity | Derived severity level |
| riskFactors | List<String> | Contributing risk factors |

### RiskItem

Individual risk finding with recommendation.

| Field | Type | Description |
|-------|------|-------------|
| id | UUID | Unique identifier |
| title | String | Brief risk title |
| description | String | Detailed explanation |
| severity | RiskSeverity | Critical/High/Medium/Low |
| affectedClauseId | UUID | Related clause (optional) |
| affectedClauseType | ClauseType | Type if clause-related |
| recommendation | String | Suggested remediation |
| legalImplication | String | Potential legal impact |

### RiskSeverity (Enum)

| Value | Score Range | Color Code | Action Required |
|-------|-------------|------------|-----------------|
| CRITICAL | 76-100 | Red | Immediate review, negotiation advised |
| HIGH | 51-75 | Orange | Legal review required |
| MEDIUM | 26-50 | Yellow | Review recommended |
| LOW | 0-25 | Green | Standard terms, minimal concern |

---

## Metadata Extraction Entities

### ContractMetadata

Structured contract metadata.

| Field | Type | Description |
|-------|------|-------------|
| parties | List<Party> | All identified parties |
| effectiveDate | LocalDate | When contract becomes active |
| expirationDate | LocalDate | When contract ends |
| hasAutoRenewal | Boolean | Auto-renewal present |
| renewalTerms | String | Renewal conditions text |
| noticePeriodDays | Integer | Days notice for termination |
| monetaryValues | List<MonetaryValue> | All financial amounts |
| contractType | String | Detected contract type (NDA, MSA, etc.) |
| jurisdiction | String | Governing jurisdiction |

### Party

Contract party information.

| Field | Type | Description |
|-------|------|-------------|
| name | String | Party name |
| role | PartyRole | FIRST_PARTY, SECOND_PARTY, OTHER |
| type | PartyType | ORGANIZATION, INDIVIDUAL |
| aliases | List<String> | Alternative names in document |
| address | String | Address if mentioned |

### PartyRole (Enum)

| Value | Description |
|-------|-------------|
| FIRST_PARTY | Primary party (usually the drafter) |
| SECOND_PARTY | Counter-party |
| OTHER | Third parties, guarantors, etc. |

### PartyType (Enum)

| Value | Description |
|-------|-------------|
| ORGANIZATION | Company, corporation, entity |
| INDIVIDUAL | Natural person |

### MonetaryValue

Financial amount with context.

| Field | Type | Description |
|-------|------|-------------|
| amount | BigDecimal | Numeric value |
| currency | String | Currency code (USD, EUR, etc.) |
| context | String | What this amount represents |
| clauseType | ClauseType | Related clause if applicable |
| isRecurring | Boolean | One-time vs recurring |
| frequency | String | Payment frequency if recurring |

---

## Contract Comparison Entities

### ComparisonResult

Result of comparing two contract versions.

| Field | Type | Description |
|-------|------|-------------|
| documentAId | String | First document ID |
| documentBId | String | Second document ID |
| documentAName | String | First document filename |
| documentBName | String | Second document filename |
| differences | List<DocumentDifference> | All identified changes |
| summary | ComparisonSummary | High-level summary |
| comparedAt | Instant | Comparison timestamp |

### DocumentDifference

Individual difference between documents.

| Field | Type | Description |
|-------|------|-------------|
| id | UUID | Unique identifier |
| lineNumberA | Integer | Line in document A (null if addition) |
| lineNumberB | Integer | Line in document B (null if deletion) |
| type | DifferenceType | ADDITION, DELETION, MODIFICATION |
| originalText | String | Text from document A |
| modifiedText | String | Text from document B |
| affectedClauseType | ClauseType | Which clause type affected |
| riskImpact | RiskImpact | FAVORABLE, UNFAVORABLE, NEUTRAL |
| riskExplanation | String | Why this impact assessment |
| significance | ChangeSignificance | MAJOR, MINOR, COSMETIC |

### DifferenceType (Enum)

| Value | Description |
|-------|-------------|
| ADDITION | New content in document B |
| DELETION | Content removed from document A |
| MODIFICATION | Content changed between versions |

### RiskImpact (Enum)

| Value | Description |
|-------|-------------|
| FAVORABLE | Change benefits the reviewing party |
| UNFAVORABLE | Change introduces risk for reviewing party |
| NEUTRAL | No significant risk impact |

### ChangeSignificance (Enum)

| Value | Description |
|-------|-------------|
| MAJOR | Material change affecting rights/obligations |
| MINOR | Notable but non-material change |
| COSMETIC | Formatting, typos, minor wording |

### ComparisonSummary

| Field | Type | Description |
|-------|------|-------------|
| totalDifferences | Integer | Count of all differences |
| additions | Integer | Count of additions |
| deletions | Integer | Count of deletions |
| modifications | Integer | Count of modifications |
| favorableChanges | Integer | Count of favorable changes |
| unfavorableChanges | Integer | Count of unfavorable changes |
| majorChanges | Integer | Count of major changes |
| affectedClauseTypes | List<ClauseType> | Clause types with changes |
| overallAssessment | String | Natural language summary |

---

## Insight Generation Entities

### ContractInsight

AI-generated analysis insights.

| Field | Type | Description |
|-------|------|-------------|
| executiveSummary | String | 300-500 word summary |
| keyFindings | List<Finding> | Top findings |
| recommendations | List<Recommendation> | Actionable suggestions |
| partyObligations | Map<String, List<String>> | Obligations per party |
| criticalDates | List<CriticalDate> | Important deadlines |
| negotiationPoints | List<String> | Suggested negotiation items |

### Finding

| Field | Type | Description |
|-------|------|-------------|
| title | String | Brief finding title |
| description | String | Detailed explanation |
| severity | RiskSeverity | Importance level |
| relatedClauseTypes | List<ClauseType> | Associated clauses |

### Recommendation

| Field | Type | Description |
|-------|------|-------------|
| title | String | Brief recommendation |
| description | String | Detailed guidance |
| priority | Priority | HIGH, MEDIUM, LOW |
| actionItems | List<String> | Specific actions to take |

### CriticalDate

| Field | Type | Description |
|-------|------|-------------|
| date | LocalDate | The date |
| description | String | What happens on this date |
| daysUntil | Integer | Days from today |
| requiresAction | Boolean | Action needed before date |

---

## Storage Strategy

### Session-Scoped Storage

All analysis data is stored in memory, keyed by session:

```java
@Component
public class AnalysisResultStore {
    // Job storage: sessionId → Map<jobId, AnalysisJob>
    private final ConcurrentHashMap<String, ConcurrentHashMap<UUID, AnalysisJob>> jobsBySession;

    // Comparison storage: sessionId → Map<comparisonId, ComparisonResult>
    private final ConcurrentHashMap<String, ConcurrentHashMap<UUID, ComparisonResult>> comparisonsBySession;

    public void cleanup(String sessionId) {
        jobsBySession.remove(sessionId);
        comparisonsBySession.remove(sessionId);
    }
}
```

### Cleanup Strategy

- Results persist until session ends
- Automatic cleanup via session listener (existing pattern)
- Configurable cleanup interval for orphaned jobs

---

## Validation Rules

### AnalysisJob
- `documentId` must reference existing SessionDocument
- `sessionId` must match authenticated user's session
- Status transitions must follow valid state machine

### Clause
- `text` required, non-empty
- `startPosition` < `endPosition`
- `confidence` required

### RiskAssessment
- `overallScore` must be 0-100
- `overallSeverity` must match score range

### ContractMetadata
- At least one party required
- Dates must be valid LocalDate
- MonetaryValue amounts must be positive

### ComparisonResult
- Both document IDs must be valid
- At least one difference expected (otherwise identical)
