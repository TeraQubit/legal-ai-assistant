# Data Model: Comprehensive System Documentation

**Feature**: 007-system-documentation
**Date**: 2026-02-08

## Overview

This feature is documentation-only — no new database entities, tables, or data structures are introduced. The "data model" for this feature describes the **documentation artifacts** themselves and their relationships.

## Documentation Entities

### DocumentationFile

Represents a single markdown documentation file within the `docs/` directory.

| Field | Type | Description |
|-------|------|-------------|
| path | String | Relative path from repository root (e.g., `docs/architecture/overview.md`) |
| title | String | Document title (H1 heading) |
| section | Enum | One of: architecture, getting-started, monitoring, configuration, api, troubleshooting |
| dependencies | List<String> | Paths of documents this file references or links to |
| user_stories | List<String> | Which spec user stories this document serves (e.g., US-1, US-2) |

### Diagram

Represents a Mermaid diagram embedded within a documentation file.

| Field | Type | Description |
|-------|------|-------------|
| id | String | Unique diagram identifier (e.g., `arch-overview`, `agent-routing`) |
| type | Enum | One of: flowchart, sequenceDiagram, classDiagram, C4Context |
| host_file | String | Path to the documentation file containing this diagram |
| description | String | Accessible text description of what the diagram shows |

### ConfigurationProperty

Represents a documented configuration property in the reference guide.

| Field | Type | Description |
|-------|------|-------------|
| name | String | Property name (e.g., `spring.data.redis.host`) |
| type | String | Value type (String, Integer, Boolean, Duration, etc.) |
| default_value | String | Default value |
| env_variable | String | Corresponding environment variable override (if any) |
| category | Enum | One of: database, ai, redis, session, cache, jwt, vectorstore, document, rag, contract, memory, actuator, logging |
| description | String | What this property controls |
| valid_values | String | Constraints or allowed values |

### APIEndpoint

Represents a documented API endpoint.

| Field | Type | Description |
|-------|------|-------------|
| method | Enum | HTTP method: GET, POST, PUT, DELETE |
| path | String | URL path (e.g., `/api/chat/stream`) |
| controller | String | Source controller class name |
| auth_required | Boolean | Whether authentication is needed |
| role_required | String | Required role (e.g., ADMIN) or null |
| request_body | String | Request body schema description |
| response_type | String | Response body schema description |
| curl_example | String | Working curl command example |

## Relationships

```mermaid
graph TD
    Index[docs/index.md] --> Arch[architecture/]
    Index --> GS[getting-started/]
    Index --> Mon[monitoring/]
    Index --> Conf[configuration/]
    Index --> API[api/]
    Index --> TS[troubleshooting.md]

    Arch --> |contains| D1[Diagrams]
    Conf --> |references| CP[ConfigurationProperties]
    API --> |references| AE[APIEndpoints]

    GS --> |links to| Conf
    GS --> |links to| TS
    Mon --> |links to| Conf
    API --> |links to| Arch
```

## Document-to-UserStory Mapping

| Document | US-1 Onboarding | US-2 Architecture | US-3 Monitoring | US-4 Config | US-5 API |
|----------|:---:|:---:|:---:|:---:|:---:|
| docs/index.md | x | x | x | x | x |
| docs/architecture/overview.md | x | x | | | |
| docs/architecture/multi-agent-system.md | | x | | | |
| docs/architecture/rag-pipeline.md | | x | | | |
| docs/architecture/caching-layer.md | | x | | x | |
| docs/architecture/security-model.md | | x | | | x |
| docs/architecture/pdf-extraction.md | | x | | | |
| docs/getting-started/prerequisites.md | x | | | | |
| docs/getting-started/local-setup.md | x | | | | |
| docs/getting-started/minimal-setup.md | x | | | | |
| docs/monitoring/overview.md | | | x | | |
| docs/monitoring/grafana-dashboards.md | | | x | | |
| docs/monitoring/prometheus-queries.md | | | x | | |
| docs/monitoring/loki-log-queries.md | | | x | | |
| docs/monitoring/custom-metrics.md | | | x | x | |
| docs/configuration/reference.md | x | | | x | |
| docs/api/reference.md | | | | | x |
| docs/api/authentication.md | | x | | | x |
| docs/troubleshooting.md | x | | | | |
