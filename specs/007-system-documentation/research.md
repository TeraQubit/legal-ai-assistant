# Research: Comprehensive System Documentation

**Feature**: 007-system-documentation
**Date**: 2026-02-08

## R1: Documentation Structure Strategy

**Decision**: Create a single comprehensive `docs/` directory with modular markdown files, linked from a central index. Existing files (README.md, QUICK_START.md, DEPLOYMENT.md) are updated to become thin entry points that cross-reference the detailed docs.

**Rationale**: The current documentation is fragmented across 4 files (README.md ~433 lines, QUICK_START.md ~130 lines, DEPLOYMENT.md ~337 lines, k8s/README.md ~172 lines) with significant overlap and gaps. A `docs/` directory structure allows:
- Each topic to be deep without bloating a single file
- Clear navigation via a central index
- Independent updates without merge conflicts
- GitHub renders markdown natively from any directory

**Alternatives considered**:
- Single mega-README: Rejected — becomes unwieldy at 2000+ lines
- Wiki-based: Rejected — not version-controlled with code
- Static site generator (Docusaurus/MkDocs): Rejected — adds build tooling complexity for a documentation-only feature; can be added later if needed

## R2: Diagram Tooling

**Decision**: Mermaid diagram notation embedded in markdown files.

**Rationale**: Mermaid is natively rendered by GitHub, GitLab, and most markdown viewers. Diagrams stay in version control, are diffable, and require no external tooling. The project already has ASCII diagrams in README.md — Mermaid is a strict upgrade in readability and maintainability.

**Alternatives considered**:
- ASCII art: Rejected — hard to maintain, limited expressiveness
- PlantUML: Rejected — requires Java/server rendering, not natively supported by GitHub
- Image files (PNG/SVG): Rejected — not diffable, requires external editors, bloats repo

## R3: Existing Documentation Gap Analysis

**Decision**: The new documentation must fill these identified gaps while preserving and improving existing content.

**Gaps found in current documentation**:

| Gap | Current State | Required State |
|-----|--------------|----------------|
| Architecture diagrams | ASCII art in README only | Mermaid diagrams for all flows |
| Agent system detail | Brief overview in README | Full routing logic, prompt patterns, extension guide |
| Caching architecture | Environment variables listed | Cache-aside pattern, namespaces, TTL strategy, invalidation |
| Monitoring usage guide | Access URLs only | Dashboard-by-dashboard walkthrough, query examples |
| Configuration reference | Scattered across README and DEPLOYMENT | Complete categorized reference with all 80+ properties |
| API reference | Endpoint list in README | Full request/response examples with curl commands |
| Troubleshooting | 5-row table in QUICK_START | 10+ scenarios with symptoms, causes, resolutions |
| RAG pipeline | Not documented | Full ingestion → embedding → retrieval → response flow |
| PDF extraction | Not documented | Strategy comparison, configuration, fallback behavior |
| Security model | Brief paragraph | Auth flows, JWT lifecycle, rate limiting, RBAC |
| Logging architecture | Not documented | JSON structure, masking rules, log levels, Loki queries |
| Database schema | Not documented | Entity relationships, key tables, migration approach |

## R4: Documentation File Organization

**Decision**: Use this file structure under `docs/`:

```
docs/
├── index.md                    # Central navigation hub
├── architecture/
│   ├── overview.md             # High-level system architecture with diagrams
│   ├── multi-agent-system.md   # Agent types, routing, orchestration
│   ├── rag-pipeline.md         # Document ingestion, embedding, retrieval
│   ├── caching-layer.md        # Redis caching strategy and patterns
│   ├── security-model.md       # Authentication, authorization, JWT
│   └── pdf-extraction.md       # Extraction strategies and OCR fallback
├── getting-started/
│   ├── prerequisites.md        # Required tools and versions
│   ├── local-setup.md          # Step-by-step local development setup
│   └── minimal-setup.md        # App + DB only (no monitoring)
├── monitoring/
│   ├── overview.md             # Monitoring stack architecture
│   ├── grafana-dashboards.md   # Dashboard-by-dashboard guide
│   ├── prometheus-queries.md   # Useful PromQL queries
│   ├── loki-log-queries.md     # LogQL query examples
│   └── custom-metrics.md       # Application-specific metrics reference
├── configuration/
│   └── reference.md            # Complete configuration property reference
├── api/
│   ├── reference.md            # Full API endpoint reference with examples
│   └── authentication.md       # Auth flows and token management
└── troubleshooting.md          # Common issues and resolutions
```

**Rationale**: Mirrors the user stories from the spec — each directory maps to a user journey (P1: getting-started + architecture, P2: monitoring + configuration, P3: api). Files are small enough to read in one sitting but deep enough to be comprehensive.

## R5: Best Practices for Technical Documentation

**Decision**: Follow these documentation standards:

1. **Every code example must be copy-pasteable** — no placeholder tokens that require editing (except API keys)
2. **Every configuration property includes**: name, type, default, description, valid values
3. **Every diagram has a text description** for accessibility
4. **Cross-references use relative links** for portability
5. **Each file starts with a brief summary** and ends with "Next Steps" linking to related docs
6. **Troubleshooting entries follow**: Symptom → Cause → Resolution format
7. **API examples use curl** as the universal HTTP client

## R6: Grafana Dashboard Documentation Approach

**Decision**: Document each dashboard with: purpose, panel descriptions, key metrics to watch, and example investigation workflows.

**Findings from dashboard analysis**:
- 5 unique dashboards across 3 Grafana folders (Operations, Data Science, All)
- **System Overview**: CPU, JVM memory, GC pauses — for JVM health monitoring
- **Cache Overview**: Hit rate, hits vs misses, Redis memory, entry count — for cache effectiveness
- **Log Overview**: Recent logs, error rate, volume by level — for log analysis
- **Application Overview**: Request rate, response time percentiles, error rate, HTTP status — for API health
- **LLM Metrics**: Token usage, call duration, model performance — for AI cost/performance tracking

## R7: API Endpoint Inventory

**Decision**: Document all 25+ endpoints across 6 controllers with full request/response examples.

**Endpoint count by controller**:
- ChatController: 3 endpoints (web UI, streaming chat, route detection)
- AuthController: 4 endpoints (login page, auth status, user info, token generation)
- ContractAnalysisController: 8 endpoints (analyze, compare, status polling, session listing)
- SessionDocumentController: 4 endpoints (upload, list, delete single, delete all)
- AdminDocumentController: 7 endpoints (CRUD + batch upload, both HTML and API)
- CacheAdminController: 2 endpoints (invalidate, stats)
- Actuator: 7 endpoints (health, readiness, liveness, info, metrics, caches, prometheus)

**Total**: 35 documented endpoints
