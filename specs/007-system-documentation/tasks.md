# Tasks: Comprehensive System Documentation

**Input**: Design documents from `/specs/007-system-documentation/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: No test tasks included — this is a documentation-only feature. Validation is manual (link checking, curl verification, Mermaid rendering).

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create the documentation directory structure and central navigation hub

- [X] T001 Create documentation directory structure: `mkdir -p docs/architecture docs/getting-started docs/monitoring docs/configuration docs/api`
- [X] T002 Create central documentation index with project summary, quick links table, full table of contents linking all 19 docs files, and technology stack summary table in `docs/index.md`

**Checkpoint**: Directory structure exists and index.md provides navigation skeleton

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: No foundational blocking tasks for this documentation feature — all user stories can begin after Phase 1 setup

**⚠️ NOTE**: Since this is documentation-only, the only dependency is the directory structure from Phase 1. All user story phases can proceed in parallel after Phase 1.

---

## Phase 3: User Story 1 - New Developer Onboarding (Priority: P1) 🎯 MVP

**Goal**: A new developer can set up the project locally and have all services running within 60 minutes by following the documentation alone.

**Independent Test**: Have a developer with no prior knowledge follow the docs on a clean machine with Java 25, Docker, and Maven installed. They should have a fully running local environment within 1 hour.

### Implementation for User Story 1

- [X] T003 [P] [US1] Write prerequisites guide with tool requirements table (Java 25, Docker, Docker Compose, Maven 3.x, Git), OS-specific notes for Windows/macOS/Linux, optional tools (curl, jq), and verification commands for each tool in `docs/getting-started/prerequisites.md`
- [X] T004 [P] [US1] Write full local development setup guide with step-by-step numbered instructions covering: clone repository, configure environment variables with `.env` file template, start all services with `docker compose up -d`, verify all 7 services are healthy with health check commands and expected output, access application at localhost:8080, access monitoring at localhost:3000/9090 in `docs/getting-started/local-setup.md`
- [X] T005 [P] [US1] Write minimal setup guide covering app + PostgreSQL only (no Redis, no monitoring), when to use minimal vs full setup, how to add components incrementally, and Spring profile configuration for running without Redis in `docs/getting-started/minimal-setup.md`
- [X] T006 [US1] Update `docs/index.md` to finalize Getting Started section links and verify all cross-references from getting-started files resolve correctly

**Checkpoint**: User Story 1 is complete — a developer can follow docs/getting-started/ to set up the entire local environment

---

## Phase 4: User Story 2 - Understanding System Architecture (Priority: P1)

**Goal**: A developer can understand the complete system architecture — components, interactions, data flows, and design patterns — by reading the architecture documentation.

**Independent Test**: Ask a developer who has read the documentation to explain the request lifecycle, agent orchestration flow, caching strategy, and security model without looking at the code.

### Implementation for User Story 2

- [X] T007 [P] [US2] Write system architecture overview with 3 Mermaid diagrams (system architecture showing all 7 services and connections, request lifecycle sequence diagram from user → API → routing → agent → LLM → response, Docker Compose deployment topology), component inventory table (component, technology, purpose, port), and data flow overview in `docs/architecture/overview.md`
- [X] T008 [P] [US2] Write multi-agent system documentation with agent type table (Name, ID, purpose, trigger keywords for all 5 agents: LEGAL_RESEARCH, CONTRACT_ANALYSIS, DOCUMENT_DRAFTING, GENERAL_LEGAL, ORCHESTRATOR), Mermaid routing workflow flowchart, simple query vs complex query flow explanation, orchestration pattern (AgentOrchestratorService → RoutingWorkflow → single agent or OrchestratorWorkersWorkflow), and how to add a new agent extension guide in `docs/architecture/multi-agent-system.md`
- [X] T009 [P] [US2] Write RAG pipeline documentation with Mermaid flow diagram (ingestion → chunking → embedding → vector storage → retrieval → context building → LLM response), configuration properties table (rag.chunking.size=1000, rag.chunking.overlap=200, rag.retrieval.top-k=5, rag.retrieval.similarity-threshold=0.7), vector store details (pgvector, HNSW index, cosine distance, 1536 dimensions), and memory management explanation (token budgets: max-context=8000, short-term=3000, session-document=2500, episodic=1500, long-term=1000) in `docs/architecture/rag-pipeline.md`
- [X] T010 [P] [US2] Write caching layer documentation with Mermaid cache-aside pattern sequence diagram, Redis namespace table (namespace, purpose, TTL, key pattern for CachedChatService, CachedAgentService, CachedAnalysisService, CachedDocumentService), distributed locking explanation (DistributedLockService), cache invalidation strategy, cache metrics tracking (cache.gets hit/miss, cache.puts, cache_size gauge), and configuration properties (spring.cache.redis.time-to-live=86400000, cache.prefix=legal-ai) in `docs/architecture/caching-layer.md`
- [X] T011 [P] [US2] Write security model documentation with 2 Mermaid authentication flow diagrams (session-based form login flow and JWT token-based API flow), endpoint security matrix from SecurityConfig.java (public endpoints, admin-only endpoints, authenticated endpoints), JWT lifecycle (generation via /api/auth/token → HS256 validation → 1-hour expiry), rate limiting (5 attempts, 15-minute lockout via LoginAttemptService), password encoding (DelegatingPasswordEncoder with BCrypt primary + plaintext legacy migration), and CORS/CSRF configuration in `docs/architecture/security-model.md`
- [X] T012 [P] [US2] Write PDF extraction pipeline documentation with extraction strategy comparison table (Strategy: auto/tika/claude/openai/gemini, Provider, Model, Max Tokens, Strengths), strategy selection logic (extraction.default-strategy=gemini), auto mode behavior, OCR fallback (HybridOCRService), and configuration properties for each provider (claude.pdf-extraction.*, openai.pdf-extraction.*, gemini.pdf-extraction.*) in `docs/architecture/pdf-extraction.md`
- [X] T013 [US2] Update `docs/index.md` to finalize Architecture section links and verify all cross-references from architecture files resolve correctly

**Checkpoint**: User Story 2 is complete — all 6 architecture docs are written with 7+ Mermaid diagrams covering every major subsystem

---

## Phase 5: User Story 3 - Monitoring and Observability Usage (Priority: P2)

**Goal**: A developer can access Grafana dashboards, query Prometheus metrics, search Loki logs, and understand custom application metrics.

**Independent Test**: Have a developer access Grafana, navigate to each documented dashboard, and successfully query logs in Loki for a specific time range and service.

### Implementation for User Story 3

- [X] T014 [P] [US3] Write monitoring stack overview with Mermaid architecture diagram (App → Prometheus scraping /actuator/prometheus every 15s + App logs → Promtail parsing JSON → Loki storage → Grafana visualization), component table (Prometheus port 9090, Grafana port 3000, Loki port 3100, Promtail), data flow description, and default access URLs/credentials (Grafana admin/admin) in `docs/monitoring/overview.md`
- [X] T015 [P] [US3] Write Grafana dashboards guide with dashboard inventory table (5 dashboards: System Overview, Cache Overview, Log Overview, Application Overview, LLM Metrics across Operations/Data Science/All folders), and for each dashboard: purpose, panel-by-panel description with metrics shown, key values to watch for anomalies, and example investigation workflow (e.g., "investigating slow responses" using Application Overview → LLM Metrics drill-down) in `docs/monitoring/grafana-dashboards.md`
- [X] T016 [P] [US3] Write Prometheus queries reference with PromQL examples organized by category: JVM health (process_cpu_usage, jvm_memory_used_bytes, jvm_gc_pause_seconds), HTTP performance (http_server_requests_seconds_count rate, p50/p95/p99 histograms, error rate by status code), cache performance (cache_gets_total hit rate, miss rate, cache_size), LLM metrics (llm_call_duration_seconds, llm_tokens_total, llm_errors_total). Each query with description, PromQL expression, and what to look for in `docs/monitoring/prometheus-queries.md`
- [X] T017 [P] [US3] Write Loki log queries guide with LogQL syntax overview, query examples: filter by log level ({job="docker"} |= "ERROR"), filter by container ({container="legal-ai-app"}), search for specific errors, count errors over time (rate({} |= "ERROR" [5m])), find slow requests, and Promtail label reference table (job, level, logger_name, container) in `docs/monitoring/loki-log-queries.md`
- [X] T018 [P] [US3] Write custom metrics reference with metric inventory table: LlmMetricsService metrics (llm_call_duration_seconds timer, llm_calls_total counter, llm_errors_total counter, llm_tokens_total counter with input/output labels, llm_cache_hits_total, llm_cache_misses_total), QueryMetricsService metrics, CacheMetricsServiceImpl metrics (cache_size gauge), common Micrometer tags (app=legal-ai-assistant, env), and how to add new custom metrics in `docs/monitoring/custom-metrics.md`
- [X] T019 [US3] Update `docs/index.md` to finalize Monitoring section links and verify all cross-references from monitoring files resolve correctly

**Checkpoint**: User Story 3 is complete — developers can navigate all dashboards, write PromQL/LogQL queries, and understand all custom metrics

---

## Phase 6: User Story 4 - Configuration Reference (Priority: P2)

**Goal**: A developer can look up any configuration property and find its name, type, default value, environment variable override, description, and valid values.

**Independent Test**: Have a developer look up any property from application.properties and find it documented with complete metadata.

### Implementation for User Story 4

- [X] T020 [US4] Write complete configuration reference with all 97 properties from `src/main/resources/application.properties` organized in categorized tables (24 categories: Application Identity, Database, JPA/Hibernate, Flyway, OpenAI, Anthropic/Claude, Google Gemini, Claude PDF Extraction, OpenAI PDF Extraction, Gemini PDF Extraction, Extraction Strategy, Session, Redis, Cache, JWT, Vector Store/pgvector, Document Upload, RAG Chunking, RAG Retrieval, Session Documents, Contract Analysis, Memory Management, Actuator, Logging). Each property documented with: name, type, default value, environment variable override (if any), description, and valid values/constraints in `docs/configuration/reference.md`
- [X] T021 [US4] Update `docs/index.md` to finalize Configuration section link and verify cross-references from configuration/reference.md resolve correctly

**Checkpoint**: User Story 4 is complete — every application.properties entry and docker-compose environment variable is documented

---

## Phase 7: User Story 5 - API Reference for Integration (Priority: P3)

**Goal**: A developer can make successful authenticated API calls using only the documentation, with working curl examples for all 35 endpoints.

**Independent Test**: Have a developer use the API docs alone to authenticate, send a chat message, upload a document, and start a contract analysis against a running local instance.

### Implementation for User Story 5

- [X] T022 [P] [US5] Write authentication guide with session-based auth flow (form login at /login), JWT token auth flow (POST /api/auth/token → Bearer token usage), working curl examples for: obtain JWT token, use token in Authorization header, check auth status, get user info, and error responses for auth failures (401 Unauthorized, 423 Locked after rate limiting) in `docs/api/authentication.md`
- [X] T023 [P] [US5] Write complete API reference with all 35 endpoints grouped by controller (ChatController: 3 endpoints, AuthController: 4, ContractAnalysisController: 8, SessionDocumentController: 4, AdminDocumentController: 7, CacheAdminController: 2, Actuator: 7). For each endpoint: HTTP method, path, description, auth requirement, role requirement, request body format, response format, and working curl example. Include error response format section and common error scenarios in `docs/api/reference.md`
- [X] T024 [US5] Update `docs/index.md` to finalize API section links and verify all cross-references from api files resolve correctly

**Checkpoint**: User Story 5 is complete — all API endpoints documented with working curl examples

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Troubleshooting guide, update existing files, and final validation

- [X] T025 Write troubleshooting guide with 12+ issues in Symptom → Cause → Resolution format organized by category (Setup: Docker Compose port conflicts, PostgreSQL connection refused, Redis connection timeout, OpenAI API key invalid, JWT secret too short; Runtime: out of memory JVM heap, file upload size exceeded, session timeout issues, login rate limit lockout; Monitoring: Grafana dashboards not loading, Prometheus not scraping metrics, Loki not receiving logs) in `docs/troubleshooting.md`
- [X] T026 [P] Update `README.md` to slim down duplicated content (remove detailed setup instructions, configuration lists, and API endpoint details that are now in docs/) and add a prominent "Documentation" section near the top linking to `docs/index.md` and key subsections
- [X] T027 [P] Update `QUICK_START.md` to add cross-references to `docs/getting-started/local-setup.md` for detailed setup, `docs/getting-started/prerequisites.md` for requirements, and `docs/troubleshooting.md` for common issues
- [X] T028 [P] Update `DEPLOYMENT.md` to add cross-references to `docs/monitoring/overview.md` for monitoring setup, `docs/configuration/reference.md` for environment variables, and `docs/architecture/overview.md` for architecture context
- [X] T029 Validate all documentation: verify all internal markdown links resolve (no dead links across all 19 docs files), verify all Mermaid diagrams use valid syntax, verify `docs/index.md` links to every file in `docs/`, and confirm all configuration properties from `application.properties` are covered in `docs/configuration/reference.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: N/A — no blocking prerequisites for documentation
- **User Story 1 (Phase 3)**: Depends on Phase 1 (directory structure + index.md skeleton)
- **User Story 2 (Phase 4)**: Depends on Phase 1 — can run in parallel with US1
- **User Story 3 (Phase 5)**: Depends on Phase 1 — can run in parallel with US1, US2
- **User Story 4 (Phase 6)**: Depends on Phase 1 — can run in parallel with US1, US2, US3
- **User Story 5 (Phase 7)**: Depends on Phase 1 — can run in parallel with all other stories
- **Polish (Phase 8)**: Depends on all user stories being complete (T025-T029 need content to cross-reference and validate)

### User Story Dependencies

- **User Story 1 (P1)**: Independent — Getting Started guides stand alone
- **User Story 2 (P1)**: Independent — Architecture docs stand alone, but overview.md links to getting-started docs
- **User Story 3 (P2)**: Independent — Monitoring docs stand alone, references configuration properties
- **User Story 4 (P2)**: Independent — Configuration reference is self-contained
- **User Story 5 (P3)**: Independent — API docs stand alone, references security-model.md from US2

### Parallel Opportunities

Within each user story, tasks marked [P] can run in parallel:
- **US1**: T003, T004, T005 (3 getting-started files) — all parallel
- **US2**: T007, T008, T009, T010, T011, T012 (6 architecture files) — all parallel
- **US3**: T014, T015, T016, T017, T018 (5 monitoring files) — all parallel
- **US4**: T020 (single file, no parallelism)
- **US5**: T022, T023 (2 API files) — parallel
- **Polish**: T026, T027, T028 (3 existing file updates) — all parallel

**Maximum parallelism**: After Phase 1, all 5 user stories can proceed simultaneously. Within US2, up to 6 tasks can run in parallel.

---

## Parallel Example: User Story 2

```bash
# Launch all architecture docs in parallel (6 independent files):
Task: "Write system architecture overview in docs/architecture/overview.md"
Task: "Write multi-agent system docs in docs/architecture/multi-agent-system.md"
Task: "Write RAG pipeline docs in docs/architecture/rag-pipeline.md"
Task: "Write caching layer docs in docs/architecture/caching-layer.md"
Task: "Write security model docs in docs/architecture/security-model.md"
Task: "Write PDF extraction docs in docs/architecture/pdf-extraction.md"

# After all complete, update index:
Task: "Update docs/index.md with finalized Architecture links"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001-T002)
2. Complete Phase 3: User Story 1 — Getting Started (T003-T006)
3. **STOP and VALIDATE**: Have a developer follow the getting-started docs to set up the project
4. A working local environment confirms MVP value

### Incremental Delivery

1. Phase 1: Setup → Directory structure ready
2. US1: Getting Started → Developers can set up the project (MVP!)
3. US2: Architecture → Developers understand the system design
4. US3: Monitoring → Developers can use observability tools
5. US4: Configuration → Developers can find and tune any setting
6. US5: API Reference → Developers can build integrations
7. Polish: Troubleshooting + cross-references → Complete documentation suite

### Parallel Team Strategy

With multiple writers:

1. Complete Phase 1 together (2 tasks)
2. Once directory structure exists:
   - Writer A: US1 (Getting Started — 3 parallel files)
   - Writer B: US2 (Architecture — 6 parallel files)
   - Writer C: US3 (Monitoring — 5 parallel files)
   - Writer D: US4 (Configuration reference)
   - Writer E: US5 (API reference — 2 parallel files)
3. All writers converge on Phase 8: Polish & Validation

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story is independently completable — docs in each section stand alone
- All Mermaid diagrams must render on GitHub (test with GitHub preview)
- All curl examples must work against a running local instance (except API key values)
- Commit after each completed user story phase for incremental progress
- Stop at any checkpoint to validate the story independently
