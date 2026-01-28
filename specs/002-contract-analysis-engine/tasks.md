# Tasks: Contract Analysis Engine

**Input**: Design documents from `/specs/002-contract-analysis-engine/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Tests are included in this task list as the project has an established testing pattern (JUnit 5, Mockito, Testcontainers).

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Backend (Spring Boot)**: `src/main/java/com/advansys/legal_ai_assistant/`
- **Tests**: `src/test/java/com/advansys/legal_ai_assistant/`
- **New package**: `analysis/` within the above paths

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create package structure and configuration

- [X] T001 Create analysis package structure with engine/, model/, service/ subdirectories in src/main/java/com/advansys/legal_ai_assistant/analysis/
- [X] T002 [P] Add java-diff-utils dependency to pom.xml for contract comparison
- [X] T003 [P] Create ContractAnalysisConfig.java with configuration properties in src/main/java/com/advansys/legal_ai_assistant/config/ContractAnalysisConfig.java
- [X] T004 [P] Add contract analysis configuration properties to application.properties

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core models and infrastructure that ALL user stories depend on

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Core Enums and Base Models

- [X] T005 [P] Create ClauseType enum with 20 clause types, display names, risk categories, and base weights in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ClauseType.java
- [X] T006 [P] Create RiskCategory enum (FINANCIAL, LEGAL, OPERATIONAL, etc.) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/RiskCategory.java
- [X] T007 [P] Create RiskSeverity enum (CRITICAL, HIGH, MEDIUM, LOW) with score ranges in src/main/java/com/advansys/legal_ai_assistant/analysis/model/RiskSeverity.java
- [X] T008 [P] Create ConfidenceLevel enum (HIGH, MEDIUM, LOW) with score ranges in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ConfidenceLevel.java
- [X] T009 [P] Create AnalysisStatus enum (PENDING, IN_PROGRESS, COMPLETED, etc.) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/AnalysisStatus.java
- [X] T010 [P] Create AnalysisStage enum (CLAUSE_EXTRACTION, RISK_SCORING, etc.) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/AnalysisStage.java

### Async Job Infrastructure

- [X] T011 Create StageResult record for per-stage outcomes in src/main/java/com/advansys/legal_ai_assistant/analysis/model/StageResult.java
- [X] T012 Create AnalysisJob class with session-scoped job tracking in src/main/java/com/advansys/legal_ai_assistant/analysis/model/AnalysisJob.java
- [X] T013 Create AnalysisResult record to hold all analysis outputs in src/main/java/com/advansys/legal_ai_assistant/analysis/model/AnalysisResult.java
- [X] T014 Create AnalysisResultStore for session-scoped in-memory storage in src/main/java/com/advansys/legal_ai_assistant/analysis/service/AnalysisResultStore.java
- [X] T015 Create ContractAnalysisJobService for async job management with CompletableFuture in src/main/java/com/advansys/legal_ai_assistant/analysis/service/ContractAnalysisJobService.java

### Tests for Foundational Components

- [X] T016 [P] Create AnalysisResultStoreTest in src/test/java/com/advansys/legal_ai_assistant/analysis/service/AnalysisResultStoreTest.java
- [X] T017 [P] Create ContractAnalysisJobServiceTest in src/test/java/com/advansys/legal_ai_assistant/analysis/service/ContractAnalysisJobServiceTest.java

**Checkpoint**: Foundation ready - user story implementation can now begin

---

## Phase 3: User Story 1 - Clause Extraction (Priority: P1) 🎯 MVP

**Goal**: Extract and categorize clauses from uploaded contracts with confidence scoring

**Independent Test**: Upload a sample contract and verify the system returns a categorized list of extracted clauses with their text content, positions, and confidence levels

### Models for User Story 1

- [X] T018 [P] [US1] Create Clause record with id, type, text, positions, confidence in src/main/java/com/advansys/legal_ai_assistant/analysis/model/Clause.java

### Engine for User Story 1

- [X] T019 [US1] Create ClauseExtractionEngine using Spring AI ChatClient for LLM-based extraction in src/main/java/com/advansys/legal_ai_assistant/analysis/engine/ClauseExtractionEngine.java
- [X] T020 [US1] Implement extraction prompt template with structured output for 20 clause types in ClauseExtractionEngine
- [X] T021 [US1] Add chunked processing support for large contracts (>50 pages) in ClauseExtractionEngine

### Service for User Story 1

- [X] T022 [US1] Create ContractAnalysisService orchestration for clause extraction stage in src/main/java/com/advansys/legal_ai_assistant/analysis/service/ContractAnalysisService.java
- [X] T023 [US1] Integrate with SessionDocumentStore to retrieve uploaded documents in ContractAnalysisService

### API for User Story 1

- [X] T024 [US1] Create ContractAnalysisController with POST /api/contracts/{documentId}/analyze endpoint in src/main/java/com/advansys/legal_ai_assistant/controller/ContractAnalysisController.java
- [X] T025 [US1] Add GET /api/contracts/analysis/{jobId} endpoint for retrieving results in ContractAnalysisController
- [X] T026 [US1] Add GET /api/contracts/analysis/{jobId}/status endpoint for lightweight polling in ContractAnalysisController

### Tests for User Story 1

- [X] T027 [P] [US1] Create ClauseExtractionEngineTest with mocked ChatClient in src/test/java/com/advansys/legal_ai_assistant/analysis/engine/ClauseExtractionEngineTest.java
- [X] T028 [P] [US1] Create ContractAnalysisServiceTest for clause extraction flow in src/test/java/com/advansys/legal_ai_assistant/analysis/service/ContractAnalysisServiceTest.java
- [X] T029 [US1] Create ContractAnalysisControllerTest for analysis endpoints in src/test/java/com/advansys/legal_ai_assistant/controller/ContractAnalysisControllerTest.java

**Checkpoint**: Clause extraction is fully functional - can extract and categorize clauses from contracts

---

## Phase 4: User Story 2 - Risk Assessment (Priority: P1)

**Goal**: Calculate risk scores for contracts and clauses with severity levels and explanations

**Independent Test**: Upload a contract and verify the system returns overall and per-clause risk scores (0-100) with severity levels and risk explanations

### Models for User Story 2

- [X] T030 [P] [US2] Create ClauseRisk record with clauseId, score, severity, factors in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ClauseRisk.java
- [X] T031 [P] [US2] Create RiskItem record with title, description, severity, recommendation in src/main/java/com/advansys/legal_ai_assistant/analysis/model/RiskItem.java
- [X] T032 [P] [US2] Create RiskAssessment record with overall score, clause risks, items, missing protections in src/main/java/com/advansys/legal_ai_assistant/analysis/model/RiskAssessment.java

### Engine for User Story 2

- [X] T033 [US2] Create RiskScoringEngine with weighted scoring algorithm in src/main/java/com/advansys/legal_ai_assistant/analysis/engine/RiskScoringEngine.java
- [X] T034 [US2] Implement base risk calculation per clause type using ClauseType weights in RiskScoringEngine
- [X] T035 [US2] Add LLM-based content risk factor assessment in RiskScoringEngine
- [X] T036 [US2] Implement missing clause detection and penalty scoring in RiskScoringEngine
- [X] T037 [US2] Add risk explanation generation with business impact context in RiskScoringEngine

### Service Integration for User Story 2

- [X] T038 [US2] Add risk scoring stage to ContractAnalysisService orchestration in ContractAnalysisService.java
- [X] T039 [US2] Update AnalysisResult to include RiskAssessment in API responses

### Tests for User Story 2

- [X] T040 [P] [US2] Create RiskScoringEngineTest with various clause risk scenarios in src/test/java/com/advansys/legal_ai_assistant/analysis/engine/RiskScoringEngineTest.java
- [X] T041 [US2] Add risk scoring test cases to ContractAnalysisServiceTest

**Checkpoint**: Risk scoring is fully functional - can assess contract risks with explanations

---

## Phase 5: User Story 3 - Metadata Extraction (Priority: P2)

**Goal**: Extract parties, dates, and monetary values from contracts

**Independent Test**: Upload a contract and verify parties, effective/expiration dates, and monetary values are correctly extracted

### Models for User Story 3

- [X] T042 [P] [US3] Create PartyRole enum (FIRST_PARTY, SECOND_PARTY, OTHER) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/PartyRole.java
- [X] T043 [P] [US3] Create PartyType enum (ORGANIZATION, INDIVIDUAL) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/PartyType.java
- [X] T044 [P] [US3] Create Party record with name, role, type, aliases in src/main/java/com/advansys/legal_ai_assistant/analysis/model/Party.java
- [X] T045 [P] [US3] Create MonetaryValue record with amount, currency, context in src/main/java/com/advansys/legal_ai_assistant/analysis/model/MonetaryValue.java
- [X] T046 [US3] Create ContractMetadata record with parties, dates, monetary values in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ContractMetadata.java

### Engine for User Story 3

- [X] T047 [US3] Create MetadataExtractionEngine using LLM for entity extraction in src/main/java/com/advansys/legal_ai_assistant/analysis/engine/MetadataExtractionEngine.java
- [X] T048 [US3] Implement party name extraction with role detection in MetadataExtractionEngine
- [X] T049 [US3] Implement date extraction (effective, expiration, renewal) in MetadataExtractionEngine
- [X] T050 [US3] Implement monetary value extraction with context in MetadataExtractionEngine

### Service Integration for User Story 3

- [X] T051 [US3] Add metadata extraction stage to ContractAnalysisService orchestration
- [X] T052 [US3] Update AnalysisResult to include ContractMetadata in API responses

### Tests for User Story 3

- [X] T053 [P] [US3] Create MetadataExtractionEngineTest with sample contracts in src/test/java/com/advansys/legal_ai_assistant/analysis/engine/MetadataExtractionEngineTest.java
- [X] T054 [US3] Add metadata extraction test cases to ContractAnalysisServiceTest

**Checkpoint**: Metadata extraction is fully functional - can extract contract details

---

## Phase 6: User Story 4 - Contract Comparison (Priority: P2)

**Goal**: Compare two contract versions and identify differences with risk impact

**Independent Test**: Upload two contract versions and verify all textual differences are identified with change types and risk assessments

### Models for User Story 4

- [X] T055 [P] [US4] Create DifferenceType enum (ADDITION, DELETION, MODIFICATION) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/DifferenceType.java
- [X] T056 [P] [US4] Create RiskImpact enum (FAVORABLE, UNFAVORABLE, NEUTRAL) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/RiskImpact.java
- [X] T057 [P] [US4] Create ChangeSignificance enum (MAJOR, MINOR, COSMETIC) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ChangeSignificance.java
- [X] T058 [P] [US4] Create DocumentDifference record with line numbers, texts, risk impact in src/main/java/com/advansys/legal_ai_assistant/analysis/model/DocumentDifference.java
- [X] T059 [P] [US4] Create ComparisonSummary record with counts and overall assessment in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ComparisonSummary.java
- [X] T060 [US4] Create ComparisonResult record with differences and summary in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ComparisonResult.java
- [X] T061 [US4] Create ComparisonJob class for async comparison tracking in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ComparisonJob.java

### Engine for User Story 4

- [X] T062 [US4] Create ContractComparisonEngine using java-diff-utils in src/main/java/com/advansys/legal_ai_assistant/analysis/engine/ContractComparisonEngine.java
- [X] T063 [US4] Implement text normalization and diff generation in ContractComparisonEngine
- [X] T064 [US4] Add change grouping and classification logic in ContractComparisonEngine
- [X] T065 [US4] Implement LLM-based risk impact assessment for changes in ContractComparisonEngine
- [X] T066 [US4] Add clause type detection for affected sections in ContractComparisonEngine

### Service for User Story 4

- [X] T067 [US4] Create ContractComparisonService for comparison orchestration in src/main/java/com/advansys/legal_ai_assistant/analysis/service/ContractComparisonService.java
- [X] T068 [US4] Add comparison storage to AnalysisResultStore

### API for User Story 4

- [X] T069 [US4] Add POST /api/contracts/compare endpoint to ContractAnalysisController
- [X] T070 [US4] Add GET /api/contracts/comparison/{jobId} endpoint for results
- [X] T071 [US4] Add GET /api/contracts/comparison/{jobId}/status endpoint for polling

### Tests for User Story 4

- [X] T072 [P] [US4] Create ContractComparisonEngineTest with diff scenarios in src/test/java/com/advansys/legal_ai_assistant/analysis/engine/ContractComparisonEngineTest.java
- [X] T073 [US4] Create ContractComparisonServiceTest in src/test/java/com/advansys/legal_ai_assistant/analysis/service/ContractComparisonServiceTest.java
- [X] T074 [US4] Add comparison endpoint tests to ContractAnalysisControllerTest

**Checkpoint**: Contract comparison is fully functional - can compare versions and assess risk impact

---

## Phase 7: User Story 5 - AI Insights and Summaries (Priority: P3)

**Goal**: Generate executive summaries and key insights with recommendations

**Independent Test**: Upload a contract and verify a 300-500 word summary is generated with key findings and recommendations

### Models for User Story 5

- [X] T075 [P] [US5] Create Priority enum (HIGH, MEDIUM, LOW) in src/main/java/com/advansys/legal_ai_assistant/analysis/model/Priority.java
- [X] T076 [P] [US5] Create Finding record with title, description, severity in src/main/java/com/advansys/legal_ai_assistant/analysis/model/Finding.java
- [X] T077 [P] [US5] Create Recommendation record with title, priority, action items in src/main/java/com/advansys/legal_ai_assistant/analysis/model/Recommendation.java
- [X] T078 [P] [US5] Create CriticalDate record with date, description, days until in src/main/java/com/advansys/legal_ai_assistant/analysis/model/CriticalDate.java
- [X] T079 [US5] Create ContractInsight record with summary, findings, recommendations in src/main/java/com/advansys/legal_ai_assistant/analysis/model/ContractInsight.java

### Engine for User Story 5

- [X] T080 [US5] Create InsightGenerationEngine using LLM for summary generation in src/main/java/com/advansys/legal_ai_assistant/analysis/engine/InsightGenerationEngine.java
- [X] T081 [US5] Implement executive summary generation (300-500 words) in InsightGenerationEngine
- [X] T082 [US5] Implement key findings extraction from clauses and risks in InsightGenerationEngine
- [X] T083 [US5] Implement recommendation generation based on risks in InsightGenerationEngine
- [X] T084 [US5] Add party obligations mapping for multi-party contracts in InsightGenerationEngine
- [X] T085 [US5] Add critical dates extraction from metadata in InsightGenerationEngine

### Service Integration for User Story 5

- [X] T086 [US5] Add insight generation stage to ContractAnalysisService orchestration
- [X] T087 [US5] Update AnalysisResult to include ContractInsight in API responses

### Tests for User Story 5

- [X] T088 [P] [US5] Create InsightGenerationEngineTest in src/test/java/com/advansys/legal_ai_assistant/analysis/engine/InsightGenerationEngineTest.java
- [X] T089 [US5] Add insight generation test cases to ContractAnalysisServiceTest

**Checkpoint**: AI insights are fully functional - can generate summaries and recommendations

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Improvements that affect multiple user stories

### Error Handling & Partial Results

- [X] T090 Implement partial results handling when stages fail in ContractAnalysisService
- [X] T091 Add stage status tracking with clear success/failure indicators
- [X] T092 Add graceful error recovery with meaningful error messages

### Observability

- [X] T093 Add structured logging for analysis operations (no contract content) across all engines
- [X] T094 Add processing duration metrics for each analysis stage
- [X] T095 Add request/completion logging in ContractAnalysisController

### Access Control

- [X] T096 Add session-based access validation to all analysis endpoints
- [X] T097 Ensure analysis results are isolated per user session

### API Polish

- [X] T098 Add GET /api/contracts/analysis/session endpoint for listing all jobs in ContractAnalysisController
- [X] T099 Add GET /api/contracts/comparison/session endpoint for listing comparisons
- [X] T100 Add DTO response classes for consistent API responses

### Integration Tests

- [X] T101 Create ContractAnalysisIntegrationTest with full analysis flow in src/test/java/com/advansys/legal_ai_assistant/integration/ContractAnalysisIntegrationTest.java
- [X] T102 Add sample contract test fixtures in src/test/resources/contracts/

### Documentation

- [X] T103 Validate implementation against quickstart.md guide
- [X] T104 Update API documentation with new endpoints

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies - can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion - BLOCKS all user stories
- **User Stories (Phase 3-7)**: All depend on Foundational phase completion
  - US1 (Clause Extraction) and US2 (Risk Scoring) are both P1 priority
  - US2 depends on US1 (needs clauses for scoring)
  - US3 (Metadata) can run in parallel with US2
  - US4 (Comparison) is independent, can run in parallel
  - US5 (Insights) depends on US1, US2, US3 (needs all data for insights)
- **Polish (Phase 8)**: Depends on all user stories being complete

### User Story Dependencies

```
Phase 2 (Foundational)
         │
         ▼
┌─────────────────┐
│ US1: Clause     │ (P1 - MVP)
│ Extraction      │
└────────┬────────┘
         │
    ┌────┴────┐
    ▼         ▼
┌────────┐ ┌────────┐
│ US2:   │ │ US3:   │  (Both P1/P2, can partially parallel)
│ Risk   │ │ Metadata│
└───┬────┘ └────┬───┘
    │           │
    └─────┬─────┘
          ▼
    ┌──────────┐
    │ US5:     │  (P3 - depends on US1, US2, US3)
    │ Insights │
    └──────────┘

┌────────────────┐
│ US4: Comparison│  (P2 - Independent, can run anytime after Phase 2)
└────────────────┘
```

### Within Each User Story

1. Models first (all [P] models in parallel)
2. Engine implementation
3. Service integration
4. API endpoints
5. Tests (can run in parallel with each other)

### Parallel Opportunities

**Phase 1 (Setup)**: T002, T003, T004 can run in parallel

**Phase 2 (Foundational)**: T005-T010 (all enums) can run in parallel, T016-T017 (tests) can run in parallel

**Phase 3 (US1)**: T027-T028 (tests) can run in parallel

**Phase 4 (US2)**: T030-T032 (models) can run in parallel, T040 (test) parallel with implementation

**Phase 5 (US3)**: T042-T045 (models) can run in parallel, T053 (test) parallel with implementation

**Phase 6 (US4)**: T055-T059 (models) can run in parallel, T072 (test) parallel with implementation

**Phase 7 (US5)**: T075-T078 (models) can run in parallel, T088 (test) parallel with implementation

---

## Parallel Example: User Story 1

```bash
# Launch all models for User Story 1:
Task: "Create Clause record in src/main/java/.../analysis/model/Clause.java"

# After models, launch tests in parallel with engine development:
Task: "Create ClauseExtractionEngineTest in src/test/.../analysis/engine/ClauseExtractionEngineTest.java"
Task: "Create ClauseExtractionEngine in src/main/.../analysis/engine/ClauseExtractionEngine.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational (CRITICAL - blocks all stories)
3. Complete Phase 3: User Story 1 (Clause Extraction)
4. **STOP and VALIDATE**: Test clause extraction independently
5. Deploy/demo if ready - users can extract clauses from contracts

### Incremental Delivery

1. Complete Setup + Foundational → Foundation ready
2. Add User Story 1 (Clause Extraction) → Test → Deploy (MVP!)
3. Add User Story 2 (Risk Scoring) → Test → Deploy (adds risk assessment)
4. Add User Story 3 (Metadata) → Test → Deploy (adds metadata extraction)
5. Add User Story 4 (Comparison) → Test → Deploy (adds version comparison)
6. Add User Story 5 (Insights) → Test → Deploy (adds AI summaries)
7. Each story adds value without breaking previous stories

### Parallel Team Strategy

With multiple developers after Foundational phase:
- Developer A: User Story 1 → User Story 2 → User Story 5
- Developer B: User Story 3 → User Story 4
- Stories complete and integrate independently

---

## Summary

| Phase | Tasks | Parallel Tasks |
|-------|-------|----------------|
| Phase 1: Setup | 4 | 3 |
| Phase 2: Foundational | 13 | 8 |
| Phase 3: US1 Clause Extraction | 12 | 4 |
| Phase 4: US2 Risk Scoring | 12 | 4 |
| Phase 5: US3 Metadata | 13 | 6 |
| Phase 6: US4 Comparison | 20 | 7 |
| Phase 7: US5 Insights | 15 | 5 |
| Phase 8: Polish | 15 | 0 |
| **Total** | **104** | **37** |

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- All tests use JUnit 5 with Mockito; integration tests use Testcontainers
