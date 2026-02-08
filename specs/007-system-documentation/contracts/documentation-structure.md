# Documentation Structure Contract

**Feature**: 007-system-documentation
**Date**: 2026-02-08

## Overview

This contract defines the structure, format, and content requirements for each documentation file. Since this is a documentation-only feature, the "contracts" define the shape and quality of documentation artifacts rather than API interfaces.

## File Contracts

### 1. docs/index.md

**Purpose**: Central navigation hub — the single entry point for all documentation.

**Required sections**:
- Project summary (2-3 sentences)
- Quick links table: Getting Started, Architecture, Monitoring, Configuration, API, Troubleshooting
- Full table of contents with all documents listed
- Technology stack summary table

**Quality criteria**:
- Every file in `docs/` must be linked from index.md
- Links use relative paths
- No dead links

---

### 2. docs/getting-started/prerequisites.md

**Required content**:
- Tool requirements table: Tool name, minimum version, installation link
- Required tools: Java 25, Docker, Docker Compose, Maven 3.x, Git
- Optional tools: curl (for API testing), jq (for JSON formatting)
- OS-specific notes for Windows, macOS, Linux
- Verification commands for each tool

---

### 3. docs/getting-started/local-setup.md

**Required content**:
- Step-by-step numbered instructions
- Clone repository
- Configure environment variables (with `.env` file template)
- Start services with Docker Compose
- Verify all services are healthy (health check commands)
- Access the application (URLs and default credentials)
- Access monitoring stack (Grafana, Prometheus URLs)

**Quality criteria**:
- Every command must be copy-pasteable
- Expected output shown after each command
- Estimated time for each major step

---

### 4. docs/getting-started/minimal-setup.md

**Required content**:
- Setup with only PostgreSQL + application (no Redis, no monitoring)
- When to use minimal vs full setup
- How to add components incrementally
- Profile configuration for running without Redis

---

### 5. docs/architecture/overview.md

**Required content**:
- High-level system architecture diagram (Mermaid)
- Component inventory table: Component, technology, purpose, port
- Request lifecycle diagram (Mermaid sequence diagram)
- Deployment topology diagram (Mermaid)
- Data flow overview

**Required diagrams** (minimum):
1. System architecture (all components and connections)
2. Request lifecycle (user → API → routing → agent → LLM → response)
3. Deployment topology (Docker Compose services)

---

### 6. docs/architecture/multi-agent-system.md

**Required content**:
- Agent type table: Name, ID, purpose, trigger keywords
- Routing workflow diagram (Mermaid flowchart)
- Simple query flow vs complex query flow
- Orchestration pattern explanation
- How to add a new agent (extension guide)

---

### 7. docs/architecture/rag-pipeline.md

**Required content**:
- RAG flow diagram (Mermaid): ingestion → chunking → embedding → storage → retrieval → context → response
- Configuration properties for RAG (chunk size, overlap, top-k, threshold)
- Vector store details (pgvector, HNSW index, cosine distance)
- Memory management (token budgets per context type)

---

### 8. docs/architecture/caching-layer.md

**Required content**:
- Cache-aside pattern diagram (Mermaid)
- Redis namespace table: Namespace, purpose, TTL, key pattern
- Cache services: CachedChatService, CachedAgentService, CachedAnalysisService, CachedDocumentService
- Distributed locking explanation
- Cache invalidation strategy
- Cache metrics (what's tracked)

---

### 9. docs/architecture/security-model.md

**Required content**:
- Authentication flow diagrams: session-based and JWT-based (Mermaid)
- Endpoint security matrix: Endpoint pattern → auth requirement → role requirement
- JWT lifecycle: generation → validation → expiry → refresh
- Rate limiting: threshold, lockout duration, implementation
- Password encoding: BCrypt + legacy plaintext migration
- CORS and CSRF configuration

---

### 10. docs/architecture/pdf-extraction.md

**Required content**:
- Extraction strategy comparison table: Strategy, provider, model, max tokens, strengths
- Strategy selection logic (auto mode)
- OCR fallback behavior
- Configuration properties for each provider

---

### 11. docs/monitoring/overview.md

**Required content**:
- Monitoring stack architecture diagram (Mermaid)
- Component table: Tool, purpose, port, access URL
- Data flow: App → Prometheus (metrics) + Promtail → Loki (logs) → Grafana (visualization)

---

### 12. docs/monitoring/grafana-dashboards.md

**Required content**:
- Dashboard inventory table: Name, folder, purpose
- For each dashboard:
  - Purpose description
  - Panel descriptions (what each panel shows)
  - Key metrics to watch
  - Example investigation workflow
- Default credentials and first-time login

---

### 13. docs/monitoring/prometheus-queries.md

**Required content**:
- PromQL query examples organized by category:
  - JVM health (memory, CPU, GC)
  - HTTP performance (request rate, latency percentiles, error rate)
  - Cache performance (hit rate, miss rate, size)
  - LLM metrics (call duration, token usage)
- Each query with: description, PromQL, what to look for

---

### 14. docs/monitoring/loki-log-queries.md

**Required content**:
- LogQL basics (syntax overview)
- Query examples:
  - Filter by log level
  - Filter by service/container
  - Search for specific error messages
  - Count errors over time
  - Find slow requests
- Label reference table

---

### 15. docs/monitoring/custom-metrics.md

**Required content**:
- Custom metric table: Name, type (counter/gauge/timer), labels, description
- Metrics from LlmMetricsService, QueryMetricsService, CacheMetricsServiceImpl
- Common tags (app, env)
- How to add new custom metrics

---

### 16. docs/configuration/reference.md

**Required content**:
- Properties organized by category (13 categories identified)
- For each property: name, type, default, env variable, description
- Category sections: Database, AI Models, PDF Extraction, JPA, Redis, Session, Cache, JWT, Vector Store, Documents, RAG, Contract Analysis, Memory, Actuator, Logging

---

### 17. docs/api/authentication.md

**Required content**:
- Session-based auth flow (form login)
- JWT token auth flow (API)
- curl examples for: login, get token, use token, check status
- Error responses for auth failures
- Rate limiting behavior

---

### 18. docs/api/reference.md

**Required content**:
- Endpoints grouped by controller
- For each endpoint: method, path, description, auth, request body, response, curl example
- All 35 endpoints documented
- Error response format

---

### 19. docs/troubleshooting.md

**Required content**:
- Minimum 10 issues in Symptom → Cause → Resolution format
- Categories: Setup, Runtime, Monitoring, Database, Redis, Authentication
- Common issues identified:
  1. Docker Compose port conflicts
  2. PostgreSQL connection refused
  3. Redis connection timeout
  4. OpenAI API key invalid
  5. JWT secret too short
  6. Out of memory (JVM heap)
  7. Grafana dashboards not loading
  8. Prometheus not scraping metrics
  9. Loki not receiving logs
  10. File upload size exceeded
  11. Session timeout issues
  12. Login rate limit lockout
