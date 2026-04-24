# Feature Specification: Bilingual Legal Document Analysis (English + Arabic)

**Feature Branch**: `013-bilingual-legal-analysis`
**Created**: 2026-04-20
**Status**: Draft
**Input**: User description: "the system should detect risks and answer any legal document and analyze and summerize any legal document (investment , contract and NDA) in English and Arabic"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Summarize a legal document in the user's chosen language (Priority: P1)

A user uploads a legal document (investment agreement, contract, or NDA) written in English or Arabic and receives a structured, easy-to-read summary in their chosen output language (English or Arabic). The summary covers the parties, effective and termination dates, core obligations, monetary amounts, governing law, and any notable clauses.

**Why this priority**: Summarization is the highest-leverage outcome — a user glancing at a 40-page agreement needs the key facts in one page. Delivering this alone gives a usable MVP even without risk detection or Q&A.

**Independent Test**: Upload a sample NDA in English, request an Arabic summary, and verify that the summary lists the correct parties, effective date, confidentiality duration, jurisdiction, and termination triggers in fluent Arabic using correct legal terminology. Repeat with an Arabic investment agreement requesting an English summary.

**Acceptance Scenarios**:

1. **Given** an English NDA is uploaded, **When** the user requests a summary in English, **Then** the summary identifies all parties, effective date, term/duration, confidentiality scope, jurisdiction, and at least one termination condition.
2. **Given** an Arabic investment agreement is uploaded, **When** the user requests a summary in Arabic, **Then** the summary is rendered right-to-left, uses standard Arabic legal terminology, and correctly captures the investment amount, equity percentage, and vesting or lock-up terms.
3. **Given** an Arabic contract is uploaded, **When** the user requests a summary in English, **Then** key entities, amounts, and dates are preserved without translation errors that change legal meaning.

---

### User Story 2 - Detect risks in a legal document with bilingual reporting (Priority: P1)

A user uploads a legal document and receives a categorized list of risks — unfavorable clauses, ambiguous language, missing standard protections, unusual or one-sided terms — each with a severity indicator, a short explanation, and a pointer to the source location in the document. The risk report is available in either English or Arabic, regardless of the document's original language.

**Why this priority**: Risk detection is the second most valuable outcome and the feature the user explicitly named first. Combined with summarization, it turns the tool into an active reviewer rather than a passive reader.

**Independent Test**: Upload a contract that contains a known unilateral termination clause, an uncapped indemnity, and a missing confidentiality carve-out. Verify all three are surfaced as High/Medium severity findings with quoted source text, available in both English and Arabic.

**Acceptance Scenarios**:

1. **Given** a contract with an uncapped indemnity clause, **When** risk analysis is run, **Then** the system flags it as High severity, quotes the clause, and explains why it is risky.
2. **Given** an Arabic NDA missing a return-of-materials clause, **When** the user requests risks in Arabic, **Then** the finding is phrased in fluent legal Arabic and identifies the missing protection.
3. **Given** a document with ambiguous wording, **When** risk analysis runs, **Then** ambiguity findings include the exact source phrase and a plain-language explanation of why it is ambiguous.
4. **Given** the document is an investment agreement, **When** risks are reported, **Then** findings include investment-specific items such as anti-dilution, drag-along/tag-along, and liquidation preference concerns when present.

---

### User Story 3 - Ask grounded questions about an uploaded legal document (Priority: P2)

A user asks natural-language questions about the contents of a previously uploaded document (e.g., "When does the NDA expire?", "ما هي شروط الإنهاء؟"). The system answers in the user's chosen language using only information from the document and provides source citations (section/clause reference or quoted passage) so the user can verify.

**Why this priority**: Q&A complements summary/risk analysis by letting users drill into specific concerns, but it is not required for a usable MVP — a correct summary and risk list covers most needs on first review.

**Independent Test**: Upload an investment agreement in English, ask three questions in Arabic ("متى تنتهي الاتفاقية؟", "ما هي شروط الاستثمار؟", "هل توجد بنود مكافحة التخفيف؟"), verify each answer is in Arabic, is correct, and quotes the source passage.

**Acceptance Scenarios**:

1. **Given** an uploaded NDA, **When** the user asks "When does the confidentiality obligation end?" in English, **Then** the answer names the duration and cites the governing clause.
2. **Given** an English contract, **When** the user asks a question in Arabic, **Then** the answer is produced in Arabic and still correctly cites the English source passage.
3. **Given** a question whose answer is not in the document, **When** the user asks it, **Then** the system explicitly states the document does not contain that information rather than inventing an answer.

---

### User Story 4 - Automatic document type and language recognition (Priority: P3)

When a user uploads a document, the system automatically detects its primary language (English or Arabic) and classifies it as investment agreement, contract, or NDA before applying type-specific analysis templates. The detected type and language are shown to the user, and the user can override the classification if it is wrong.

**Why this priority**: Auto-detection improves accuracy of summaries and risk detection for the three prioritized document types, but the user can still operate the system effectively by manually selecting the type.

**Independent Test**: Upload one document of each type in each language (six total). Verify language is detected correctly and type is correctly classified with a confidence indicator; force a misclassification by uploading a mislabeled file and confirm the user can override.

**Acceptance Scenarios**:

1. **Given** an Arabic NDA is uploaded, **When** detection runs, **Then** language is identified as Arabic and type as NDA with an accompanying confidence level.
2. **Given** the system misclassifies a document, **When** the user overrides the type, **Then** subsequent analysis uses the user-selected type.
3. **Given** a document outside the three supported types, **When** it is uploaded, **Then** the system flags it as "unsupported type — best-effort analysis" rather than silently treating it as one of the three.

---

### Edge Cases

- **Mixed-language documents**: Document body in English with Arabic schedules or appendices, or vice versa. System SHOULD analyze both sections and indicate the mix in the summary.
- **Scanned/image-based PDFs**: Documents provided as scans need OCR before analysis; Arabic OCR must preserve diacritics and ligatures sufficiently for legal accuracy. If OCR confidence is low, the system warns the user that findings may be unreliable.
- **Right-to-left rendering**: Arabic output must render right-to-left with correct punctuation and number handling in both UI and any exported summary/risk report.
- **Legal terminology divergence**: Some English legal terms (e.g., "consideration", "indemnity") have no single Arabic equivalent; the system uses the most accepted legal-Arabic term and optionally shows the English term parenthetically.
- **Question in a third language**: User asks a question in a language other than English or Arabic. System responds (in the user's selected output language) that only English and Arabic are supported, without attempting to answer.
- **Empty or extremely short documents**: A one-page letter of intent still produces a valid (if short) summary; a document under a minimum text threshold is rejected with a clear reason.
- **Document exceeds supported size**: Files over the supported length are rejected or truncated with a clear notice to the user indicating what was not analyzed.
- **Conflicting clauses**: When a document contradicts itself (e.g., two different termination dates), the system flags the conflict as a High-severity risk rather than picking one.
- **Non-legal document uploaded**: If a user uploads a document that is clearly not legal in nature (e.g., a recipe), the system detects this and declines to produce a spurious summary.
- **Disclaimers**: Every summary, risk report, and answer includes a plain-language disclaimer that the output is informational and not a substitute for qualified legal counsel.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST accept legal documents uploaded by users in common document formats (PDF, DOCX, plain text) for analysis.
- **FR-002**: System MUST automatically detect whether a document's primary language is English or Arabic, and expose the detected language to the user.
- **FR-003**: System MUST classify an uploaded document as one of: Investment Agreement, Contract, or NDA, with a confidence indicator, and allow the user to override the classification.
- **FR-004**: System MUST generate a structured summary of a document that includes, at minimum: parties, effective date, term/duration, key obligations, monetary amounts, governing law/jurisdiction if stated, and termination conditions.
- **FR-005**: System MUST identify risks in the document, grouped by severity (High / Medium / Low), each risk including: a short title, a plain-language explanation, the quoted source passage, and (when applicable) a suggested mitigation.
- **FR-006**: System MUST apply document-type-specific risk templates — for example, for NDAs check duration, scope, return-of-materials, and carve-outs; for investment agreements check anti-dilution, liquidation preferences, drag-along/tag-along, and vesting; for contracts check indemnity caps, termination symmetry, and governing law.
- **FR-007**: Users MUST be able to ask natural-language questions about an uploaded document and receive answers that are grounded in the document with visible citations to source passages.
- **FR-008**: System MUST allow the user to select the output language (English or Arabic) for summaries, risk reports, and Q&A answers independently of the document's original language.
- **FR-009**: System MUST render Arabic output right-to-left with correct handling of numerals, punctuation, and mixed-direction text (e.g., when quoting English passages inside an Arabic answer).
- **FR-010**: System MUST preserve the accuracy of named entities (parties, dates, amounts) across translation; numeric values MUST NOT be altered when producing output in the other language.
- **FR-011**: System MUST use standard legal terminology appropriate to each language, optionally showing the corresponding English term in parentheses when an Arabic term is used for a concept whose standard English equivalent adds clarity.
- **FR-012**: System MUST explicitly refuse to fabricate answers — if the document does not support a claim, the system states that the information is not present rather than guessing.
- **FR-013**: System MUST include a clear disclaimer on every summary, risk report, and Q&A response indicating the output is informational and not legal advice.
- **FR-014**: System MUST support bilingual input on the same session — a user may upload an English document and ask questions in Arabic (or vice versa) and receive answers in their chosen language.
- **FR-015**: System MUST handle scanned/image-based documents by applying OCR before analysis and MUST warn the user when OCR confidence is below a reliable threshold.
- **FR-016**: System MUST perform best-effort analysis on any legal document the user uploads. When the document does not match investment agreement, contract, or NDA, the system MUST display a clear "unsupported type — best-effort analysis" banner and apply a generic legal-document analysis template (parties, dates, obligations, generic risk categories) rather than a type-specific template or misclassifying it as one of the three primary types.
- **FR-017**: System MUST retain an uploaded document and its derived analyses for the duration of the user's session so that summaries, risk reports, and Q&A all draw from the same source.
- **FR-018**: System MUST flag conflicting or contradictory clauses in the same document as High-severity risk findings.

### Key Entities *(include if feature involves data)*

- **Legal Document**: A user-uploaded file being analyzed. Attributes: original language, detected document type, user-confirmed type, page/length metadata, extraction quality indicator.
- **Summary**: A structured, language-specific representation of the document's essential facts (parties, dates, obligations, amounts, jurisdiction, termination).
- **Risk Finding**: An identified issue in a document. Attributes: severity, category (e.g., "one-sided clause", "missing protection", "ambiguity", "conflict"), quoted source passage, source location, explanation, optional suggested mitigation, output language.
- **Q&A Exchange**: A user question paired with the system's grounded answer. Attributes: question language, answer language, cited source passages, confidence/uncertainty indicator.
- **Analysis Session**: The context linking a single uploaded document to all derived summaries, risk findings, and Q&A exchanges produced for it.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: For 95% of uploaded documents up to the supported length, the user receives a complete summary within 60 seconds.
- **SC-002**: For 95% of uploaded documents, the user receives an initial risk report within 90 seconds.
- **SC-003**: Summaries correctly identify all named parties, dates, and monetary amounts in at least 90% of a curated benchmark set of investment agreements, contracts, and NDAs — measured separately for English and Arabic inputs.
- **SC-004**: For the three primary supported types (investment agreement, contract, NDA), risk detection surfaces at least 80% of issues that a qualified legal reviewer identifies on the same benchmark set, with no more than 15% false-positive rate. (For out-of-scope legal documents analyzed in best-effort mode, this target does not apply — see FR-016.)
- **SC-005**: Native Arabic speakers rate Arabic output as equivalent in clarity and legal-terminology accuracy to English output on a matched benchmark, within a 10-percentage-point quality gap.
- **SC-006**: The system correctly classifies documents as investment agreement, contract, NDA, or "other legal document" on at least 90% of a benchmark set covering each of the three primary types plus a mix of out-of-scope legal documents, in each language.
- **SC-007**: At least 95% of Q&A answers include at least one citation to a specific source passage in the document.
- **SC-008**: When the document does not contain the answer to a question, the system declines to answer (rather than fabricating) in at least 98% of such cases on a test set of intentionally unanswerable questions.
- **SC-009**: At least 90% of users complete the upload → receive-summary → receive-risk-report flow on first attempt without needing to contact support.
- **SC-010**: Numeric values (amounts, percentages, dates) appear identically in both English and Arabic outputs in 100% of cases where the document contains them unambiguously.

## Assumptions

- Users interact with the system through the existing authenticated session model — no new authentication surface is introduced by this feature.
- The three document types named by the user (investment agreement, contract, NDA) are the primary supported types with dedicated type-specific risk templates. Other legal documents (e.g., employment agreements, leases, partnership deeds, terms of service) are analyzed on a best-effort basis using a generic legal-document template, with a visible "unsupported type" banner so users understand the accuracy guarantees differ.
- Output language is user-selectable per request rather than locked to the document's language; this is the most flexible default and covers the common need to translate an Arabic contract into an English summary (and vice versa).
- Risk detection is based on general legal best-practices and document-type-specific templates; it is not jurisdiction-specific legal advice, and every output includes a disclaimer to that effect.
- Document retention follows the existing session-document retention policy — uploaded documents and their analyses live for the duration of the user's session and are not persisted beyond it unless the user explicitly saves them.
- Industry-standard document size limits apply (multi-tens of megabytes, up to roughly 100 pages) — exact limits are governed by existing upload policy, not redefined here.
- The feature extends the existing document-upload, risk-detection, and chat-Q&A capabilities already present in the system rather than replacing them.
