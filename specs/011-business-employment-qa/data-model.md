# Data Model: Business & Employment General Q&A

**Feature**: 011-business-employment-qa
**Date**: 2026-03-29

## Overview

This feature requires **no new database entities or schema changes**. The scope restriction is implemented entirely through prompt engineering and routing logic. All existing data models (chat messages, sessions, users, documents) remain unchanged.

## Logical Entities (Code-Level Only)

These are not persisted — they exist as enums, constants, or prompt text within the application code.

### TopicScope (Routing Classification Result)

Represents the classification of a user query by the routing workflow.

| Attribute       | Type   | Description                                         |
|-----------------|--------|-----------------------------------------------------|
| category        | enum   | BUSINESS, EMPLOYMENT, OUT_OF_SCOPE                  |
| confidence      | string | HIGH, MEDIUM, LOW (as returned by the AI classifier)|
| detectedTopic   | string | Human-readable topic label (e.g., "family law")     |

**Usage**: Returned by the scope-check step in `RoutingWorkflow`. If category is `OUT_OF_SCOPE`, the system returns a polite decline without invoking any agent.

### In-Scope Topic Definitions

**Employment Topics** (configured in GeneralLegalAgent prompt):
- Termination and wrongful dismissal
- Wages, overtime, and compensation
- Workplace discrimination and harassment
- Employee rights and protections
- Leave policies
- Workplace safety
- Non-compete / NDA (employment context)
- Unemployment benefits
- Worker classification

**Business Topics** (configured in GeneralLegalAgent prompt):
- Business formation (LLC, corporation, partnership)
- Contracts and agreements
- Intellectual property basics
- Business compliance and licensing
- Small business regulations
- Commercial leases
- Business disputes
- General business tax concepts

## Existing Entities (Unchanged)

The following existing entities are used but not modified:

- **ChatMessage** (PostgreSQL): Stores user/assistant messages — no changes
- **Session** (Redis + PostgreSQL): Manages user sessions — no changes
- **User** (PostgreSQL): User accounts — no changes
- **DocumentMetadata** (PostgreSQL): Uploaded documents — no changes
- **VectorStore** (pgvector): Knowledge base embeddings — no changes
