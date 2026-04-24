# Phase 1 Data Model: Bilingual Legal Document Analysis

**Feature**: `013-bilingual-legal-analysis`
**Date**: 2026-04-20

All entities below are additive on top of the existing schema. The only persisted change is a Flyway migration `V013__add_bilingual_document_columns.sql` that adds nullable columns to the existing `session_documents` table — all other entities are transient DTOs returned over the API and, where appropriate, cached in Redis keyed by `{documentId}:{artifact}:{outputLanguage}`.

---

## 1. `SessionDocument` (existing entity, extended)

Represents a user-uploaded document within a session. Already persisted in Postgres. New fields added by this feature:

| Field                      | Type                          | Nullable | Notes                                                                  |
|----------------------------|-------------------------------|----------|------------------------------------------------------------------------|
| `detectedLanguage`         | `VARCHAR(2)` → enum `EN`,`AR` | yes      | Set at ingestion by `LanguageDetectionService`. Null until processed. |
| `detectedType`             | `VARCHAR(16)` → see below     | yes      | `INVESTMENT`, `CONTRACT`, `NDA`, `OTHER`. Null until classified.       |
| `userOverrideType`         | `VARCHAR(16)`                 | yes      | User-supplied override. Takes precedence over `detectedType`.         |
| `classificationConfidence` | `DOUBLE PRECISION` 0.0–1.0    | yes      | Null if not computed or if user-overridden.                           |
| `ocrConfidence`            | `DOUBLE PRECISION` 0.0–1.0    | yes      | Null if no OCR was needed (native-text PDF).                          |

**Derived accessor** (non-persisted): `effectiveType()` returns `userOverrideType` if set, else `detectedType`, else `OTHER`.

**Validation rules**:
- `detectedLanguage` MUST be set before any summary or risk report can be generated (FR-002, FR-008).
- `effectiveType()` MUST be one of the enum values; `OTHER` triggers the "unsupported type — best-effort analysis" banner (FR-016, Q1).
- `ocrConfidence < 0.75` triggers a user-facing warning in the upload response.

**State transitions** (on `SessionDocument`):
1. `UPLOADED` → parse → `PARSED` (existing)
2. `PARSED` → classify (language + type) → `CLASSIFIED` (new state)
3. `CLASSIFIED` → chunk + embed → `READY` (existing)
4. From `READY`: user may request summary / risks / Q&A in any supported language; on user override of type, cache entries keyed by the prior `effectiveType()` are invalidated.

---

## 2. `DocumentClassification` (new DTO — not persisted)

Returned inline in the upload response and by the classify endpoint.

```
DocumentClassification {
  detectedLanguage: "EN" | "AR"
  detectedType: "INVESTMENT" | "CONTRACT" | "NDA" | "OTHER"
  confidence: number (0.0..1.0)
  userOverridable: boolean (always true for now)
  banner: string | null   // populated when detectedType == "OTHER"
}
```

**Validation rules**:
- `confidence` MUST be in `[0.0, 1.0]`.
- When `detectedType == "OTHER"`, `banner` MUST be a non-empty localized string (e.g., `"Unsupported document type — best-effort analysis applied"` in English, or its Arabic equivalent).

---

## 3. `BilingualSummaryResponse` (new DTO — not persisted, cached in Redis)

```
BilingualSummaryResponse {
  documentId: string (UUID)
  outputLanguage: "EN" | "AR"
  documentType: "INVESTMENT" | "CONTRACT" | "NDA" | "OTHER"
  classificationConfidence: number
  bannerMessage: string | null
  parties: [
    { name: string, role: string }
  ]
  effectiveDate: ISO-8601 date | null
  terminationDate: ISO-8601 date | null
  termDescription: string | null
  monetaryAmounts: [
    { label: string, amount: string, currency: string | null }
  ]
  governingLaw: string | null
  keyObligations: [ string ]
  notableClauses: [
    { title: string, summary: string, sourceLocation: string | null }
  ]
  markdown: string   // rendered Markdown of all fields, localized and RTL-aware
  disclaimer: string
  generatedAt: ISO-8601 timestamp
}
```

**Validation rules**:
- `outputLanguage` MUST match the language of every free-text field — enforced at generation time by prompt; validated post-hoc by asserting Arabic-script ratio in text fields when `outputLanguage == "AR"`.
- Numeric fields (`amount`, `effectiveDate`, `terminationDate`) MUST be identical across English and Arabic views of the same document (SC-010); the cache stores both views keyed by `{documentId}:summary:{lang}` and a cross-language diff test asserts this.
- `disclaimer` MUST be non-empty (FR-013).

**Cache key**: `summary:{documentId}:{outputLanguage}` in Redis, TTL matches session TTL. Invalidated on document deletion or type override.

---

## 4. `RiskFinding` and `RiskReportResponse` (new DTOs — not persisted, cached)

```
RiskFinding {
  id: string               // stable per-document finding id
  severity: "HIGH" | "MEDIUM" | "LOW"
  category: string         // e.g., "unilateral-termination", "uncapped-indemnity", "missing-return-of-materials"
  title: string            // localized
  quotedSourcePassage: string   // original-language quote, always preserved in source language
  sourceLocation: string   // e.g., "Section 7.2" or "Clause (b)"
  explanation: string      // localized
  mitigation: string | null // localized
}

RiskReportResponse {
  documentId: string
  outputLanguage: "EN" | "AR"
  documentType: "INVESTMENT" | "CONTRACT" | "NDA" | "OTHER"
  findings: [ RiskFinding ]
  summaryCounts: { high: int, medium: int, low: int, total: int }
  overallAssessment: "HIGH_RISK" | "MEDIUM_RISK" | "LOW_RISK"
  overallAssessmentExplanation: string  // localized
  markdown: string
  disclaimer: string
  generatedAt: ISO-8601 timestamp
}
```

**Validation rules**:
- `summaryCounts.total == findings.length` and `high + medium + low == total`.
- `overallAssessment` derivation (FR-005, spec acceptance scenario 2):
  - any `HIGH` finding → `HIGH_RISK`
  - else any `MEDIUM` → `MEDIUM_RISK`
  - else → `LOW_RISK`
- `quotedSourcePassage` MUST be verbatim from the original document (not translated); when rendered inside an Arabic `markdown` output, it is wrapped in `<bdi>…</bdi>` for correct bidirectional display (R6).
- When `documentType == "OTHER"`, `RiskReportResponse.markdown` includes the banner as its first block.

**Cache key**: `risks:{documentId}:{outputLanguage}:{effectiveType}` (type is included because changing the type changes the risk template).

---

## 5. `QAExchange` (new DTO — not persisted beyond chat memory)

Existing chat memory (`PostgresChatMemory` + `MemoryManager`) already persists user/assistant messages per session. This feature adds two fields to the message metadata for bilingual Q&A:

```
QAMetadata {
  questionLanguage: "EN" | "AR"
  answerLanguage: "EN" | "AR"
  citedPassages: [
    { documentId: string, passage: string, sourceLocation: string }
  ]
  confidence: "HIGH" | "MEDIUM" | "LOW"
  declinedReason: "OUT_OF_SCOPE" | "NOT_IN_DOCUMENT" | null
}
```

**Validation rules**:
- `citedPassages.length >= 1` for any answer that is not a decline (SC-007: ≥ 95%). When empty, the `declinedReason` MUST be set.
- When `declinedReason == "NOT_IN_DOCUMENT"`, the answer text MUST state the information is not present (FR-012) — no fabrication.
- `answerLanguage == outputLanguage` request parameter, regardless of `questionLanguage`.

---

## 6. `LanguageCode` (new enum)

```
enum LanguageCode {
  EN,   // display: "English", locale: "en"
  AR;   // display: "العربية",  locale: "ar"
}
```

- Used on request DTOs (`outputLanguage` query/body param) and as the discriminator for cache keys, prompt branches, and RTL UI styling.
- Default value across all endpoints when omitted: `EN` — preserves existing behavior of English-only clients.

---

## Relationships

```
User (existing)
  └── Session (existing, 1:N)
        └── SessionDocument (existing, 1:N; extended by this feature)
              ├── DocumentClassification (1:1, transient — materialized at ingest)
              ├── BilingualSummaryResponse (1:N — one per outputLanguage, cached)
              ├── RiskReportResponse (1:N — one per outputLanguage × effectiveType, cached)
              └── QAExchange (1:N — via existing chat memory, with QAMetadata)
```

---

## Migration

`src/main/resources/db/migration/V013__add_bilingual_document_columns.sql`:

```sql
ALTER TABLE session_documents
    ADD COLUMN detected_language VARCHAR(2),
    ADD COLUMN detected_type VARCHAR(16),
    ADD COLUMN user_override_type VARCHAR(16),
    ADD COLUMN classification_confidence DOUBLE PRECISION,
    ADD COLUMN ocr_confidence DOUBLE PRECISION;

CREATE INDEX idx_session_documents_detected_type ON session_documents(detected_type);
```

All columns are nullable and default to NULL; existing rows are unaffected and will be classified lazily on next access or bulk-classified by a one-shot batch job (outside this feature's scope).
