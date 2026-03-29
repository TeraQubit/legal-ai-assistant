# Research: Business & Employment General Q&A

**Feature**: 011-business-employment-qa
**Date**: 2026-03-29

## Research Task 1: Scope Filtering Approach

**Question**: What is the best approach to restrict the system to business and employment topics only?

**Decision**: Use a two-layer approach — prompt-level instruction + routing-level classification.

**Rationale**:
- **Layer 1 (Prompt)**: Modify the GeneralLegalAgent system prompt to explicitly list only business and employment topics, and instruct the model to decline out-of-scope queries. This is the primary enforcement mechanism since the AI model follows system prompt instructions.
- **Layer 2 (Routing)**: Add a scope-check step in `RoutingWorkflow` that classifies whether the query is about business, employment, or out-of-scope. Out-of-scope queries get a pre-built polite decline response without consuming a full agent call. This provides a faster response for clearly off-topic queries and reduces unnecessary AI inference costs.

**Alternatives considered**:
- **Keyword-based filtering only**: Rejected — too brittle; legal questions are nuanced and keywords can't capture intent reliably.
- **New "ScopeFilterAgent"**: Rejected — over-engineering for a constraint that can be handled by modifying the routing prompt and general agent prompt.
- **Prompt-only approach (no routing change)**: Considered viable but adds latency for obviously off-topic queries. The routing layer already makes an AI call to classify, so adding scope awareness there is efficient.

## Research Task 2: Topic Classification Categories

**Question**: How should business and employment topics be defined for classification?

**Decision**: Define two in-scope categories with specific subtopics:

**Employment topics**:
- Termination and wrongful dismissal
- Wages, overtime, and compensation
- Workplace discrimination and harassment
- Employee rights and protections
- Leave policies (sick leave, family leave, etc.)
- Workplace safety and OSHA
- Non-compete and non-disclosure agreements (employment context)
- Unemployment benefits
- Worker classification (employee vs. contractor)

**Business topics**:
- Business formation (LLC, corporation, partnership, sole proprietorship)
- Contracts and agreements (general business contracts)
- Intellectual property basics (trademarks, copyrights, patents)
- Business compliance and licensing
- Small business regulations
- Commercial leases (business context)
- Business disputes and resolution
- Tax obligations (general business tax concepts)

**Out-of-scope topics** (explicitly excluded):
- Family law (divorce, custody, child support)
- Criminal law and criminal defense
- Immigration law
- Landlord-tenant (residential)
- Personal injury
- Estate planning and wills
- Bankruptcy (personal)

**Rationale**: Clear categorization allows the AI model to make accurate classification decisions. The explicit out-of-scope list helps with boundary cases.

## Research Task 3: Out-of-Scope Response Pattern

**Question**: How should the system respond to out-of-scope queries?

**Decision**: Return a structured, empathetic decline message that:
1. Acknowledges the user's question
2. Explains the system's current focus (business and employment)
3. Suggests the user consult an appropriate professional
4. Does NOT attempt to answer the out-of-scope question

**Example response template**:
> I appreciate your question, but it falls outside my current area of focus. I specialize in **business** and **employment** legal topics.
>
> For questions about [detected topic], I'd recommend consulting a [relevant type] attorney or legal professional who can provide specialized guidance.
>
> If you have any questions about business formation, contracts, workplace rights, or employment law, I'm here to help!

**Rationale**: A helpful decline maintains user trust and sets clear expectations. Suggesting alternatives shows the system is still trying to help, even when it can't directly answer.

## Research Task 4: Impact on Other Agents

**Question**: Should the scope restriction apply to all agents or just GENERAL_LEGAL?

**Decision**: The scope restriction applies at the routing level, affecting all agents:
- **GENERAL_LEGAL**: Prompt narrowed to business + employment only
- **CONTRACT_ANALYSIS**: Remains fully functional (contracts are in-scope for business)
- **DOCUMENT_DRAFTING**: Restricted to business and employment documents only (via prompt update)
- **LEGAL_RESEARCH**: Restricted to business and employment research only (via prompt update)
- **ORCHESTRATOR**: Inherits scope from routing — out-of-scope queries are filtered before reaching it

**Rationale**: If we only restrict GENERAL_LEGAL but allow other agents to handle any topic, a user could ask "Research family law cases" and get routed to LEGAL_RESEARCH, bypassing the scope restriction. The routing layer must enforce scope for all paths.

**Alternatives considered**:
- **Restrict only GeneralLegalAgent**: Rejected — creates a loophole through other agent routes.
- **Add scope check to every agent individually**: Rejected — duplicates logic. Better to centralize at routing level.

## Research Task 5: Welcome Message Update

**Question**: What should the updated welcome message look like?

**Decision**: Update `chat.html` to reflect the narrowed scope:

```html
<p>Hello! I'm your AI Legal Assistant. I can help with general legal information related to <strong>business</strong> and <strong>employment</strong> topics.</p>
<p>What can I help you with?</p>
<ul>
    <li><strong>Employment</strong> - Termination, wages, discrimination, workplace rights</li>
    <li><strong>Business</strong> - LLCs, contracts, trademarks, compliance</li>
    <li><strong>Contract Analysis</strong> - Review business and employment agreements</li>
    <li><strong>Document Drafting</strong> - Create business and employment documents</li>
</ul>
<p><em>Note: I provide general information, not legal advice. Laws vary by jurisdiction.</em></p>
```

**Rationale**: The welcome message sets user expectations immediately. Listing specific subtopics helps users understand what they can ask about.
