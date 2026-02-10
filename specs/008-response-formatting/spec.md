# Feature Specification: Well-Formatted Response Output

**Feature Branch**: `008-response-formatting`
**Created**: 2026-02-09
**Status**: Draft
**Input**: User description: "The message returned to the user should be formatted well. For example, if the user uploaded a legal document and asked about the risks in this document, the response should include structured risk analysis with risk levels, summary tables, and actionable next steps."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Structured Risk Analysis Response (Priority: P1)

A user uploads a legal document (e.g., a service agreement) and asks the system to identify risks. The system returns a well-formatted response that includes a clear introductory summary, numbered risk items each with a risk level indicator, descriptive explanation referencing specific clauses, impact assessment, and a summary table showing all risk areas with their severity levels at a glance.

**Why this priority**: Risk analysis is the most common and highest-value use case for a legal AI assistant. A poorly formatted wall of text undermines user trust and makes critical legal risks easy to miss. Structured formatting directly impacts the user's ability to act on the information.

**Independent Test**: Can be fully tested by uploading any legal contract and asking "What are the risks in this document?" — the response should display clearly structured sections with risk levels, clause references, and a summary table.

**Acceptance Scenarios**:

1. **Given** a user has uploaded a legal document, **When** the user asks about risks in the document, **Then** the response includes a brief introductory summary stating the analysis perspective
2. **Given** a user has uploaded a legal document, **When** the user asks about risks, **Then** each identified risk is displayed as a numbered item with a title, risk level (High / Medium-High / Medium / Low), explanation referencing specific clauses, and an impact section
3. **Given** a user has uploaded a legal document, **When** the risk analysis is complete, **Then** a summary table is displayed showing all risk areas and their severity levels using visual indicators
4. **Given** a user has uploaded a legal document with no significant risks, **When** the user asks about risks, **Then** the response clearly states that no significant risks were identified and provides a brief positive assessment

---

### User Story 2 - Actionable Next Steps and Recommendations (Priority: P2)

After presenting a risk analysis or any legal document review, the system provides a clearly formatted "Recommended Next Steps" section. This section is organized by context (e.g., "if the agreement is already signed" vs. "if not yet signed") with bulleted action items that the user can immediately act upon. The section ends with an invitation for the user to request deeper analysis.

**Why this priority**: Identifying risks is only half the value — users need actionable guidance on what to do next. Well-formatted next steps convert analysis into action and increase engagement with the system.

**Independent Test**: Can be fully tested by requesting any document analysis — the response should end with a clearly separated recommendations section containing categorized, actionable bullet points.

**Acceptance Scenarios**:

1. **Given** a risk analysis has been generated, **When** the response is displayed, **Then** it includes a "Recommended Next Steps" section with categorized action items
2. **Given** a document analysis is complete, **When** the next steps are shown, **Then** each recommendation is a concrete, actionable item (not vague advice)
3. **Given** a risk analysis is complete, **When** the response is displayed, **Then** it ends with a prompt inviting the user to request deeper analysis or alternative perspectives

---

### User Story 3 - Consistent Formatting Across All Response Types (Priority: P3)

All AI-generated responses follow a consistent formatting structure regardless of the type of question asked (risk analysis, clause explanation, contract comparison, general legal questions). Responses use proper headings, numbered lists for sequential items, bullet points for non-sequential items, bold text for emphasis on key terms, and tables where comparative data is presented.

**Why this priority**: Consistency builds user trust and learnability. Users should develop a mental model of how the system presents information so they can quickly scan responses for the information they need.

**Independent Test**: Can be fully tested by asking three different types of questions (risk analysis, clause explanation, general question) and verifying that all follow consistent formatting conventions.

**Acceptance Scenarios**:

1. **Given** a user asks any legal question, **When** the response is generated, **Then** it uses proper markdown formatting including headings, lists, bold text, and tables where appropriate
2. **Given** a user asks about contract comparison, **When** the response is displayed, **Then** differences are shown in a structured format with clear labels for each document
3. **Given** a user asks a simple factual legal question, **When** the response is generated, **Then** it uses concise formatting appropriate to the complexity of the answer (not over-formatted)

---

### User Story 4 - Perspective-Aware Responses (Priority: P4)

When analyzing a legal document, the system identifies the relevant parties and presents the analysis from a clear perspective (e.g., "from Advansys ESC's perspective"). The user can request the analysis to be presented from a different party's perspective, and the system reformats the response accordingly.

**Why this priority**: Legal document analysis is inherently perspective-dependent. Making the analysis perspective explicit and switchable adds significant value for users who need to understand both sides of an agreement.

**Independent Test**: Can be tested by uploading a two-party agreement and requesting analysis first from one party's perspective, then the other.

**Acceptance Scenarios**:

1. **Given** a multi-party legal document is uploaded, **When** the user asks for risk analysis, **Then** the response clearly states which party's perspective the analysis is from
2. **Given** an analysis has been generated from one perspective, **When** the user asks to see it from the other party's perspective, **Then** the system reformats the analysis with risks and recommendations adjusted for the new perspective

---

### Edge Cases

- What happens when the document contains no identifiable risks? The system should provide a positive assessment with a brief explanation rather than an empty risk section.
- How does the system handle very long documents with many risks? Risks should be prioritized by severity, with the most critical risks shown first. If more than 10 risks are identified, a summary table should appear at the top for quick scanning.
- What happens when the document is in a language other than the user's preferred language? The response formatting should be in the same language as the user's query.
- How does the system handle ambiguous or incomplete documents? The response should explicitly note which sections are unclear or incomplete and flag them as areas requiring human review.
- What happens when the user asks a follow-up question about a specific risk? The system should provide a detailed breakdown of that specific risk while maintaining the same formatting structure.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST format all AI-generated responses as structured markdown (headings, numbered lists, bullet points, bold text, and tables) which the frontend chat UI renders as rich formatted output
- **FR-002**: System MUST include a brief introductory summary at the beginning of every risk analysis response, stating the analysis scope and perspective
- **FR-003**: System MUST present each identified risk as a numbered item containing: a title, a risk level indicator (High, Medium-High, Medium, Low), an explanation referencing specific document clauses, and an impact assessment
- **FR-004**: System MUST include a summary table at the end of risk analysis responses showing all risk areas with their corresponding severity levels using visual indicators
- **FR-005**: System MUST include a "Recommended Next Steps" section at the end of analysis responses with categorized, actionable items
- **FR-006**: System MUST maintain consistent formatting conventions across all response types (risk analysis, clause explanation, contract comparison, general questions)
- **FR-007**: System MUST clearly state the analysis perspective (which party's viewpoint) in multi-party document analysis
- **FR-008**: System MUST support switching the analysis perspective to a different party when requested by the user
- **FR-009**: System MUST prioritize risks by severity level, displaying the highest-severity risks first
- **FR-010**: System MUST adapt response verbosity to match the complexity of the question — simple questions receive concise answers, complex analyses receive detailed structured responses
- **FR-011**: System MUST format responses in the same language as the user's query
- **FR-012**: System MUST end analysis responses with an invitation for the user to request deeper analysis or alternative views

### Key Entities

- **Response Template**: Defines the structure and sections for each type of response (risk analysis, clause explanation, comparison, general question). Contains section order, heading hierarchy, and formatting rules.
- **Risk Item**: An identified risk within a document, containing a title, risk level, clause reference, explanation, and impact description. Belongs to a risk analysis response.
- **Risk Summary**: An aggregated view of all risk items, presented as a table with risk area names and severity indicators. Generated from the collection of risk items.
- **Recommendation**: An actionable next step derived from the analysis, categorized by context (e.g., pre-signature vs. post-signature). Contains a description and optional sub-items.
- **Analysis Perspective**: The party viewpoint from which the analysis is conducted. Determines how risks, obligations, and recommendations are framed.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 90% of risk analysis responses contain all required sections (introduction, numbered risks with levels, summary table, next steps) as verified by automated formatting validation
- **SC-002**: Users can identify the top 3 risks in a document within 30 seconds of reading the response, as measured by user testing
- **SC-003**: All responses are valid markdown that the frontend chat UI renders correctly as rich formatted output with no broken formatting elements
- **SC-004**: 95% of risk items include a specific clause reference from the source document
- **SC-005**: Response formatting is consistent across all response types, with no more than 2 formatting style variations across the entire system
- **SC-006**: Users rate the clarity and usefulness of formatted responses at 4 out of 5 or higher in satisfaction surveys

## Assumptions

- The LLM generates raw markdown text which the backend streams via SSE to the frontend chat UI; the UI is responsible for rendering it as rich formatted output (headings, tables, bold, lists, emoji indicators). No HTML conversion or post-processing occurs on the backend.
- The existing AI model (via Spring AI) can be guided through prompt engineering to produce well-structured markdown without requiring post-processing
- Risk levels follow a four-tier scale: High, Medium-High, Medium, Low
- The system currently returns plain or minimally formatted text responses, and this feature enhances the formatting layer without changing the underlying analysis logic
- Response formatting instructions will be incorporated into the system prompts and/or response templates used by the agent orchestration layer