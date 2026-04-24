# Phase 0 Research: Bilingual Legal Document Analysis

**Feature**: `013-bilingual-legal-analysis`
**Date**: 2026-04-20

This document resolves technical unknowns surfaced in `plan.md` and records the rationale for each choice so implementation can proceed without re-investigating.

---

## R1. Language detection approach

**Decision**: Hybrid — script-based primary detection (Unicode range check) with LLM fallback for mixed-script documents.

**Rationale**:
- Script-based detection is deterministic, instant, and requires no external calls. Arabic-script characters live in Unicode blocks `U+0600–U+06FF` (Arabic), `U+0750–U+077F` (Arabic Supplement), and `U+FB50–U+FDFF` (Presentation Forms-A). Counting the ratio of Arabic-script to Latin-script characters over a sample of extracted text is sufficient to classify a document as "primarily English", "primarily Arabic", or "mixed".
- For documents classified "mixed" (both scripts > 15%), a single LLM call is used to determine the primary body language (distinguishing a document with an Arabic appendix from a truly bilingual document).
- No external language-detection library is added; this avoids new dependencies and the runtime cost of loading trained models.

**Alternatives considered**:
- **Apache Tika's language detection** — pulls in extra transitive dependencies and is trained primarily for broader Latin languages; not substantially better for Arabic vs. a direct script check.
- **LLM-only detection** — accurate but costs a token call per ingestion, which is wasteful for the ~95% of documents that are unambiguously one language.
- **Third-party services (Google Cloud Language API, AWS Comprehend)** — adds an external dependency and new credentials; unjustified when the problem is a 2-language classification.

**Implementation notes**: Implement in `LanguageDetectionService` with `LanguageCode detect(String text)` and `LanguageCode detect(String text, ChatModel fallback)`. Threshold: ≥ 85% of alphabetic characters in one script → classify as that language; otherwise mixed → LLM fallback.

---

## R2. Document type classification

**Decision**: Two-stage classifier — rules-based keyword pass first, LLM zero-shot classification if no rule fires with high confidence. Classification runs once per document at ingestion time and the result is stored on `SessionDocument`.

**Rationale**:
- Legal document types carry highly specific vocabulary ("mutual non-disclosure", "shareholder", "series A preferred stock", "اتفاقية عدم إفشاء"). A small curated set of EN+AR keywords covers the majority of clean documents in < 10 ms with no token cost.
- When the rules don't fire confidently (score below threshold), an LLM call with a structured output schema (`{type: "INVESTMENT"|"CONTRACT"|"NDA"|"OTHER", confidence: 0.0–1.0, reasoning: "..."}`) provides an authoritative fallback.
- Classification is cached on the document; subsequent summary/risk requests reuse the cached type, so the LLM call is amortized across many downstream operations.

**Alternatives considered**:
- **Embedding-based classifier (kNN over seed documents)** — adds setup complexity (curated seed corpus with embeddings in pgvector, periodic re-indexing) for a 4-class problem where LLM zero-shot is already reliable.
- **Fine-tuned classifier** — overkill for 4 classes; fine-tune latency (data labeling + training) exceeds shipping velocity and isn't justified until we observe zero-shot classification accuracy below SC-006's 90% target.

**Implementation notes**: `DocumentClassificationService.classify(String text, LanguageCode lang)` returns `DocumentClassification(type, confidence, detectedLanguage)`. Store on `SessionDocument.detectedType` + `SessionDocument.classificationConfidence`. Allow user override via `PATCH /api/session/documents/{id}/classification`.

---

## R3. Structured output format for summaries and risk reports

**Decision**: JSON schemas enforced via Spring AI's `BeanOutputConverter<T>`, with rendering to Markdown on the backend before returning to the client.

**Rationale**:
- Structured JSON output is reliably produced by GPT-4o and is the idiomatic Spring AI pattern (already present in the codebase via `ChatModel`). It enables deterministic downstream formatting, partial-field validation, and caching by canonical representation.
- Storing the JSON shape separately from its rendered Markdown lets us produce Arabic and English views from the same underlying data if needed — and makes it trivial to verify SC-010 (numeric parity: the same numeric fields appear in both language views by construction).
- Markdown is already the front-end rendering target (marked.js + DOMPurify + highlight.js) — no new client-side code required.

**Summary schema** (informal):
```
BilingualSummaryResponse {
  documentId: string
  outputLanguage: "en" | "ar"
  documentType: "INVESTMENT"|"CONTRACT"|"NDA"|"OTHER"
  parties: [ { name, role } ]
  effectiveDate, terminationDate: string | null
  termDescription: string | null
  monetaryAmounts: [ { label, amount, currency } ]
  governingLaw: string | null
  keyObligations: [ string ]
  notableClauses: [ { title, summary } ]
  disclaimer: string
}
```

**Risk report schema**:
```
RiskReportResponse {
  documentId: string
  outputLanguage: "en" | "ar"
  findings: [ {
    id: string, severity: "HIGH"|"MEDIUM"|"LOW",
    category: string, title: string,
    quotedSourcePassage: string, sourceLocation: string,
    explanation: string, mitigation: string | null
  } ]
  summaryCounts: { high, medium, low, total }
  overallAssessment: "High Risk"|"Medium Risk"|"Low Risk"
  disclaimer: string
}
```

**Alternatives considered**:
- **Free-form Markdown only** — simpler but violates SC-010 (number parity is impossible to verify without parsing), complicates caching, and makes testing risk-detection coverage (SC-004) much harder.
- **XML output** — no advantage over JSON given Spring AI tooling; unfamiliar to the existing codebase.

---

## R4. Bilingual prompt engineering and legal-terminology accuracy

**Decision**: Single agent per task (summary / risk) with language-conditional system prompt branches, augmented by a curated EN↔AR legal-terminology glossary injected as a system message.

**Rationale**:
- One agent per concern (summary vs. risk) keeps routing simple and caching effective; the `outputLanguage` parameter selects the appropriate prompt branch at call time rather than duplicating agents per language.
- Legal Arabic terminology is highly specialized (e.g., "indemnity" → "تعويض", "consideration" → "العوض / المقابل", "liquidation preference" → "أفضلية التصفية"). A small curated glossary (~50 high-frequency terms) injected into the system prompt constrains the model's vocabulary and cuts the "native-speaker quality gap" (SC-005) measurably.
- Few-shot examples (one EN→EN, one AR→AR, one EN-doc→AR-summary, one AR-doc→EN-summary) are included in the system prompt to anchor output style, structure, and RTL punctuation handling.

**Alternatives considered**:
- **Separate agents per language (EnglishSummaryAgent, ArabicSummaryAgent)** — doubles maintenance, doubles prompt-drift risk; cache key already includes language so no architectural benefit.
- **Translate-then-analyze pipeline (Arabic doc → English translation → English analysis → Arabic translation of output)** — lossy (legal meaning bleeds across two translation boundaries) and slower. Direct bilingual analysis is preferred.

**Implementation notes**: `BilingualSummaryPrompt.forLanguage(LanguageCode)` returns the system prompt with glossary + few-shots prepended. Glossary curated in `LegalTerminologyGlossary` as a static Map (maintainable by hand; not auto-generated).

---

## R5. Arabic OCR quality across existing providers

**Decision**: Default Arabic OCR to **Gemini 2.0 Flash** (existing `GeminiPDFExtractionService`), with OpenAI GPT-4o Vision as a fallback when Gemini is unavailable. Tika-only path is retained for native-text PDFs (no OCR needed).

**Rationale**:
- The codebase already has three extraction services (Tika, Claude, OpenAI, Gemini). Gemini 2.0 Flash is the default for the extraction strategy (`extraction.default-strategy=gemini` in `application.properties`) and in informal testing it handles Arabic ligatures and diacritics well relative to the alternatives.
- Detection flow: (1) Tika attempts text extraction; if text density passes threshold, skip OCR. (2) Otherwise, route to Gemini. (3) On Gemini failure or rate limit, fall back to OpenAI Vision.
- OCR confidence is set low (<0.75) when either: extraction yields fewer than 50 characters per page on average, or the LLM flags "text extraction appears unreliable" in its response. The ingestion pipeline surfaces this to the user as "scan quality is low — findings may be unreliable" (per spec Edge Cases).

**Alternatives considered**:
- **Add Tesseract with Arabic language pack** — a separate binary dependency and container image changes; quality on legal documents with Arabic diacritics is notably worse than current LLM-based extraction.
- **Azure/AWS OCR** — new external dependency, new credentials; not justified when existing LLM-based paths are working.

---

## R6. Right-to-left (RTL) rendering in the existing chat UI

**Decision**: Add `dir="auto"` on message containers and override to `dir="rtl"` when the server-reported `outputLanguage` is `ar`. Extend `chat.css` with a small RTL-specific rule set covering text-align, list-bullet position, code-block direction, and bidirectional embedding of English citations inside Arabic prose.

**Rationale**:
- Browsers' native `dir="auto"` and `dir="rtl"` are battle-tested and sufficient for prose; marked.js emits plain HTML that the browser's bidi algorithm handles correctly once direction is declared on the container.
- The chat UI currently hard-codes `direction: ltr`; a small CSS override scoped via a `.rtl` class on the message bubble resolves all text alignment, bullet positioning, and blockquote rendering without modifying marked.js output.
- English passages quoted inside Arabic answers (e.g., risk findings that cite the original English clause) should remain left-to-right; wrapping them in a `<bdi>` tag in the server-generated Markdown ensures the bidi algorithm keeps them intact.

**Alternatives considered**:
- **Translate English citations into Arabic for display** — loses verifiability; users cannot cross-reference the quoted passage against the original document.
- **Use a third-party RTL library (bidi.js)** — unnecessary; native browser bidi is correct for prose once `dir` is declared.

**Implementation notes**: The client tracks the chosen `outputLanguage` in `localStorage` (alongside existing session settings) and adds/removes `.rtl` on the chat root element. The language toggle lives in the chat header UI.

---

## R7. Caching strategy for bilingual outputs

**Decision**: Cache key = `{documentId}:{artifact}:{outputLanguage}` in Redis (existing `spring.cache.redis`), TTL matches session lifetime. Cache is invalidated on document deletion (already handled by `CacheInvalidationService`) and on user-override of document type.

**Rationale**:
- Summary and risk report are deterministic functions of `(document content, output language, type template)`. Caching avoids re-running LLM calls when the user toggles between Arabic and English views.
- The existing `CachedAgentService` caches per-prompt; adding a per-artifact cache keyed on language + document is a small extension.
- On user type-override, the type-specific template changes, invalidating the cache entry.

**Alternatives considered**:
- **No cache** — unacceptable latency when a user toggles language; SC-001/SC-002 deadlines would be blown on repeat views.
- **Cache only the raw JSON, render Markdown on every view** — fine for summaries, marginal gain; adopted as-is.

---

## R8. Routing and scope gating for bilingual queries

**Decision**: `RoutingWorkflow.checkScope()` is made language-aware — Arabic queries are scoped using Arabic keyword hints; the scope-decline message is rendered in the caller's requested `outputLanguage`. Upload-triggered analyses (summary, risk) bypass scope checks entirely (they are always in-scope by virtue of being document-grounded operations).

**Rationale**:
- The existing scope gate rejects queries outside business/employment topics; keyword sets are English-only today. Arabic equivalents are added to avoid false-positive rejections on Arabic business questions.
- Decline messages are already context-specific; building a bilingual variant is a small localized addition.

**Alternatives considered**:
- **Disable scope gating entirely for Arabic** — weakens the product guardrail and invites misuse.
- **Translate Arabic queries to English before scope check** — a translation call per query is wasteful; native keyword support is simpler.

---

## Summary of resolved clarifications

The feature specification has **no open `[NEEDS CLARIFICATION]` markers** after the Q1 resolution in `/speckit.specify`. All Technical Context fields above are concrete values grounded in the existing codebase (Java 25, Spring Boot 3.5.9-SNAPSHOT, Spring AI 1.1.0, Postgres 16 + pgvector, Redis 7). No further clarification is required to proceed to Phase 1.
