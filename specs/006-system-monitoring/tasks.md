# Tasks: System Monitoring & Observability Dashboard

**Input**: Design documents from `/specs/006-system-monitoring/`
**Prerequisites**: plan.md ✓, spec.md ✓, research.md ✓, data-model.md ✓, contracts/ ✓

**Tests**: Included per project pattern (JUnit 5, Mockito, Testcontainers)

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2)
- Include exact file paths in descriptions

## Path Conventions

- **Backend (Spring Boot)**: `src/main/java/com/advansys/legal_ai_assistant/`
- **Tests**: `src/test/java/com/advansys/legal_ai_assistant/`
- **Resources**: `src/main/resources/`
- **Docker**: `docker/`
- **Kubernetes**: `k8s/`
- **New package**: `metrics/` within the backend paths

---

## Phase 1: Setup (Dependencies & Configuration)

**Purpose**: Add Prometheus dependencies and prepare monitoring infrastructure files

- [X] T001 Add micrometer-registry-prometheus dependency to pom.xml
- [X] T002 [P] Add Prometheus endpoint to management.endpoints.web.exposure.include in src/main/resources/application.properties
- [X] T003 [P] Create metrics package directory at src/main/java/com/advansys/legal_ai_assistant/metrics/
- [X] T004 [P] Create docker/prometheus/ directory structure
- [X] T005 [P] Create docker/grafana/ directory structure with provisioning/datasources/, provisioning/dashboards/, and dashboards/ subdirectories
- [X] T006 [P] Create docker/loki/ directory structure
- [X] T007 [P] Create docker/promtail/ directory structure

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core monitoring infrastructure that MUST be complete before ANY user story can be implemented

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Prometheus Configuration

- [X] T008 Create Prometheus scrape configuration in docker/prometheus/prometheus.yml targeting app:8080/actuator/prometheus with 15s scrape interval
- [X] T009 Create MetricsConfig.java in src/main/java/com/advansys/legal_ai_assistant/config/MetricsConfig.java with Micrometer common tags (app=legal-ai-assistant, env=${CACHE_ENV:local})

### Grafana Configuration

- [X] T010 [P] Create Grafana datasource provisioning in docker/grafana/provisioning/datasources/datasources.yml with Prometheus (http://prometheus:9090) and Loki (http://loki:3100) data sources
- [X] T011 [P] Create Grafana dashboard provisioning config in docker/grafana/provisioning/dashboards/dashboards.yml pointing to /var/lib/grafana/dashboards/

### Loki & Promtail Configuration

- [X] T012 [P] Create Loki configuration in docker/loki/loki-config.yml with local filesystem storage, 30-day retention, and compaction settings
- [X] T013 [P] Create Promtail configuration in docker/promtail/promtail-config.yml to collect Docker container logs with app, level, and container labels

### Docker Compose Integration

- [X] T014 Add Prometheus service to docker-compose.yml with prom/prometheus:v2-latest image, port 9090, volume mount for prometheus.yml
- [X] T015 Add Grafana service to docker-compose.yml with grafana/grafana:10-alpine image, port 3000, volume mounts for provisioning and dashboards, depends_on prometheus and loki
- [X] T016 Add Loki service to docker-compose.yml with grafana/loki:2-latest image, port 3100, volume mount for loki-config.yml
- [X] T017 Add Promtail service to docker-compose.yml with grafana/promtail:2-latest image, volume mounts for promtail-config.yml and /var/lib/docker/containers (read-only), depends_on loki

### Foundation Tests

- [X] T018 [P] Create MetricsConfigTest.java in src/test/java/com/advansys/legal_ai_assistant/config/MetricsConfigTest.java verifying common tags are applied
- [X] T019 [P] Create MetricsIntegrationTest.java in src/test/java/com/advansys/legal_ai_assistant/integration/MetricsIntegrationTest.java verifying /actuator/prometheus endpoint returns Prometheus format

**Checkpoint**: Foundation ready — monitoring stack runs with `docker-compose up -d`, Prometheus scrapes app, Grafana accessible at :3000

---

## Phase 3: User Story 1 — Cache Performance Visibility (Priority: P1) 🎯 MVP

**Goal**: Real-time cache metrics dashboard showing hit/miss rates, memory usage, and per-namespace breakdown

**Independent Test**: Access Grafana Cache Overview dashboard at localhost:3000. Send a chat query, then repeat it — cache hit counter increments within 15 seconds on dashboard.

### Enhanced Cache Metrics

- [X] T020 [US1] Enhance CacheMetricsServiceImpl.java in src/main/java/com/advansys/legal_ai_assistant/cache/CacheMetricsServiceImpl.java to register per-namespace cache gauges (size per cache name) with MeterRegistry
- [X] T021 [US1] Create CustomMetricsRegistrar.java in src/main/java/com/advansys/legal_ai_assistant/metrics/CustomMetricsRegistrar.java to register Redis memory gauges (redis_memory_used_bytes, redis_memory_max_bytes) and Redis connection count gauge by calling RedisTemplate INFO commands
- [X] T022 [US1] Enhance RedisHealthIndicator.java in src/main/java/com/advansys/legal_ai_assistant/cache/RedisHealthIndicator.java to include Redis memory details (used_memory, maxmemory, evicted_keys) in health response

### Cache Dashboard

- [X] T023 [US1] Create Grafana cache dashboard JSON at docker/grafana/dashboards/cache-overview.json with panels: Cache Hit Rate (%), Cache Hits vs Misses (stacked bar), Redis Memory Usage (gauge), Cache Entry Count (stat per namespace), Eviction Rate (time series), Redis Connection Pool (stat)
- [X] T024 [US1] Add cache alert rules to cache-overview.json: cache hit rate < 50% for 5min (warning), Redis down for 1min (critical)

### Tests for US1

- [X] T025 [P] [US1] Create CustomMetricsRegistrarTest.java in src/test/java/com/advansys/legal_ai_assistant/metrics/CustomMetricsRegistrarTest.java verifying Redis memory gauges are registered with MeterRegistry
- [X] T026 [P] [US1] Update CacheMetricsServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CacheMetricsServiceTest.java to verify per-namespace gauge registration

**Checkpoint**: User Story 1 complete — cache dashboard shows real-time metrics, alerts configured for cache miss rate and Redis availability

---

## Phase 4: User Story 2 — Structured Log Visualization (Priority: P2)

**Goal**: Searchable, filterable log dashboard in Grafana using Loki as log backend

**Independent Test**: Open Grafana Explore page, select Loki data source, query `{app="legal-ai-assistant"}` — recent application logs appear. Filter by `level="ERROR"` — only error logs shown. Search for keyword — matching logs returned within 2 seconds.

### Log Configuration Enhancement

- [X] T027 [US2] Update logback-spring.xml in src/main/resources/logback-spring.xml to add log sanitization pattern for sensitive fields (API keys, passwords, tokens) using replace/regex in LogstashEncoder
- [X] T028 [US2] Add structured MDC fields to key service classes: add correlationId, userId, and sessionId context to CachedChatService.java and CachedAnalysisService.java via MDC.put() calls

### Log Dashboard

- [X] T029 [US2] Create Grafana log dashboard JSON at docker/grafana/dashboards/log-overview.json with panels: Recent Logs (log panel with Loki query), Error Rate Over Time (time series from log level counts), Log Volume by Level (stacked bar), Component Filter (variable dropdown for logger_name)
- [X] T030 [US2] Add log-based alert rule to log-overview.json: error rate spike > 10 errors/min for 5min (warning)

### Tests for US2

- [X] T031 [P] [US2] Add log sanitization test to existing test suite verifying that sensitive patterns (password=, apiKey=, token=) are redacted in log output

**Checkpoint**: User Story 2 complete — logs searchable by level/component/keyword in Grafana, sensitive data redacted, error rate alerts configured

---

## Phase 5: User Story 3 — System Metrics for Model Optimization (Priority: P3)

**Goal**: Dashboards showing LLM API usage, query patterns, response time distributions, and resource utilization for optimization insights

**Independent Test**: Send several chat queries and contract analysis requests. Open Grafana LLM Metrics dashboard — LLM call count, latency histogram, and token usage panels show data. Application Overview shows request rate and percentile response times.

### LLM Metrics Instrumentation

- [X] T032 [US3] Create LlmMetricsService.java in src/main/java/com/advansys/legal_ai_assistant/metrics/LlmMetricsService.java with Micrometer Counter (llm_calls_total), Timer (llm_call_duration_seconds), Counter (llm_tokens_total with input/output tags), Counter (llm_errors_total)
- [X] T033 [US3] Integrate LlmMetricsService into CachedAgentService.java in src/main/java/com/advansys/legal_ai_assistant/cache/CachedAgentService.java by recording llm_calls, llm_call_duration, llm_cache_hits, llm_cache_misses on each agent call
- [X] T034 [US3] Integrate LlmMetricsService into CachedChatService.java in src/main/java/com/advansys/legal_ai_assistant/cache/CachedChatService.java by recording chat-specific LLM metrics

### Query Metrics Instrumentation

- [X] T035 [US3] Create QueryMetricsService.java in src/main/java/com/advansys/legal_ai_assistant/metrics/QueryMetricsService.java with Counter (query_total by type), Timer (query_duration_seconds by type and cached), Counter (analysis_jobs_total by type and status), Counter (document_uploads_total, document_embeddings_total)
- [X] T036 [US3] Integrate QueryMetricsService into ChatController.java in src/main/java/com/advansys/legal_ai_assistant/controller/ChatController.java to record query metrics on each chat request
- [X] T037 [US3] Integrate QueryMetricsService into ContractAnalysisController.java in src/main/java/com/advansys/legal_ai_assistant/controller/ContractAnalysisController.java to record analysis job metrics
- [X] T038 [US3] Integrate QueryMetricsService into SessionDocumentController.java in src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java to record document upload and embedding metrics

### Application & LLM Dashboards

- [X] T039 [P] [US3] Create Grafana application dashboard JSON at docker/grafana/dashboards/application-overview.json with panels: Request Rate (req/s by endpoint), Response Time Percentiles (p50/p95/p99), Error Rate (%), HTTP Status Distribution (pie), Active Requests (gauge), Top Endpoints by Latency (table)
- [X] T040 [P] [US3] Create Grafana LLM dashboard JSON at docker/grafana/dashboards/llm-metrics.json with panels: LLM Call Rate (by operation), LLM Latency Histogram (p50/p95/p99), Token Usage (input/output stacked bar), Cache Effectiveness (hit rate gauge), Error Rate (by error type), Cost Estimate (stat based on token usage)
- [X] T041 [P] [US3] Create Grafana system dashboard JSON at docker/grafana/dashboards/system-overview.json with panels: CPU Usage (system + process), JVM Memory (heap + non-heap stacked), GC Pauses (time series), Thread Count, DB Connection Pool (stat panels), Disk Usage (gauge)

### Alert Rules for US3

- [X] T042 [US3] Add alert rules to application-overview.json: HTTP 5xx rate > 5% for 5min (critical), p95 latency > 5s for 5min (warning)
- [X] T043 [US3] Add alert rules to llm-metrics.json: LLM error rate > 10% for 5min (critical)
- [X] T044 [US3] Add alert rules to system-overview.json: JVM heap > 85% for 10min (warning), DB pool exhausted for 2min (critical)

### Tests for US3

- [X] T045 [P] [US3] Create LlmMetricsServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/metrics/LlmMetricsServiceTest.java verifying counters and timers are correctly incremented
- [X] T046 [P] [US3] Create QueryMetricsServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/metrics/QueryMetricsServiceTest.java verifying query, analysis, and document metrics are recorded

**Checkpoint**: User Story 3 complete — LLM usage, query patterns, and system resources visible in Grafana dashboards with alert rules

---

## Phase 6: User Story 4 — Custom Dashboard Views (Priority: P3)

**Goal**: Role-appropriate Grafana dashboard views for different stakeholder groups

**Independent Test**: Log into Grafana as admin — see all dashboards organized in folders. Access "Operations" folder — cache, system, and log dashboards. Access "Data Science" folder — LLM metrics and query pattern dashboards.

### Grafana Organization

- [X] T047 [US4] Update Grafana dashboard provisioning in docker/grafana/provisioning/dashboards/dashboards.yml to organize dashboards into folders: Operations (cache-overview, system-overview, log-overview), Data Science (llm-metrics, application-overview), and All (all dashboards)
- [X] T048 [US4] Create Grafana organization configuration in docker/grafana/provisioning/dashboards/dashboards.yml setting default home dashboard to application-overview.json

### Grafana Auth & Access

- [X] T049 [US4] Add Grafana environment variables to docker-compose.yml for security: GF_SECURITY_ADMIN_PASSWORD (from .env), GF_USERS_ALLOW_SIGN_UP=false, GF_AUTH_ANONYMOUS_ENABLED=false
- [X] T050 [US4] Add Grafana configuration in docker-compose.yml for alerting: GF_UNIFIED_ALERTING_ENABLED=true, GF_ALERTING_ENABLED=false (use unified alerting only)

**Checkpoint**: User Story 4 complete — dashboards organized by role, Grafana authentication configured, alerting enabled

---

## Phase 7: Kubernetes Deployment

**Purpose**: Add monitoring stack manifests for Kubernetes deployment

### Prometheus Kubernetes

- [X] T051 [P] Create k8s/base/prometheus-configmap.yaml with Prometheus scrape configuration targeting app service on port 8080
- [X] T052 [P] Create k8s/base/prometheus-deployment.yaml with Prometheus StatefulSet (prom/prometheus:v2-latest, 1Gi storage, 512Mi memory request)
- [X] T053 [P] Create k8s/base/prometheus-service.yaml with ClusterIP service on port 9090

### Grafana Kubernetes

- [X] T054 [P] Create k8s/base/grafana-configmap.yaml with datasource and dashboard provisioning configuration
- [X] T055 [P] Create k8s/base/grafana-deployment.yaml with Grafana Deployment (grafana/grafana:10-alpine, 256Mi memory request, dashboard volume mounts)
- [X] T056 [P] Create k8s/base/grafana-service.yaml with ClusterIP service on port 3000

### Loki & Promtail Kubernetes

- [X] T057 [P] Create k8s/base/loki-deployment.yaml with Loki StatefulSet (grafana/loki:2-latest, 512Mi memory request, 5Gi storage)
- [X] T058 [P] Create k8s/base/loki-service.yaml with ClusterIP service on port 3100
- [X] T059 [P] Create k8s/base/promtail-daemonset.yaml with Promtail DaemonSet (grafana/promtail:2-latest, host path mount for /var/log/pods)

### Kustomization Updates

- [X] T060 Update k8s/base/kustomization.yaml to include prometheus, grafana, loki, and promtail resources
- [X] T061 [P] Update k8s/overlays/local/kustomization.yaml with monitoring patches for local development (NodePort for Grafana)
- [X] T062 [P] Update k8s/overlays/production/kustomization.yaml with monitoring patches for production (external managed services option, persistent volumes)

**Checkpoint**: Monitoring stack deployable to Kubernetes with `kubectl apply -k k8s/overlays/local/`

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Security hardening, documentation, and final validation

### Security

- [X] T063 Add NetworkPolicy rules to k8s/base/networkpolicy.yaml restricting /actuator/prometheus access to Prometheus pod only
- [X] T064 Add Prometheus endpoint security note to src/main/resources/application.properties (document that endpoint is open but restricted by network policy)

### Documentation

- [X] T065 [P] Update README.md with monitoring stack documentation (access URLs, default credentials, dashboard descriptions)
- [X] T066 [P] Update DEPLOYMENT.md with monitoring deployment instructions for Docker Compose and Kubernetes
- [X] T067 [P] Update QUICK_START.md with monitoring quick start commands

### Validation

- [X] T068 Run quickstart.md validation checklist for all user stories
- [X] T069 Run all unit tests and verify passing
- [X] T070 Verify monitoring stack memory usage < 500MB total (188MB actual)
- [X] T071 Verify application performance not degraded (Health: 5-7ms, Auth: 73-83ms)
- [X] T072 Verify graceful degradation — app works when monitoring stack is stopped

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Setup) ──────────────────────────────────────────────────────┐
                                                                       │
Phase 2 (Foundational) ───────────────────────────────────────────────┤
         │                                                             │
         ├──► Phase 3 (US1: Cache Metrics) ──────┬──► Phase 7 (K8s)  │
         │                                        │         │          │
         ├──► Phase 4 (US2: Log Viz) ────────────┤         ├──► Phase 8 (Polish)
         │                                        │         │
         ├──► Phase 5 (US3: System Metrics) ─────┤         │
         │                                        │         │
         └──► Phase 6 (US4: Custom Views) ───────┘─────────┘

                                    All phases complete ◄─────┘
```

### User Story Dependencies

| User Story | Depends On | Can Parallel With |
|------------|------------|-------------------|
| US1 (Cache Metrics) | Foundational | US2, US3, US4 |
| US2 (Log Viz) | Foundational | US1, US3, US4 |
| US3 (System Metrics) | Foundational | US1, US2, US4 |
| US4 (Custom Views) | US1, US3 (needs dashboards to exist) | US2 |

### Within Each User Story

1. Instrumentation / configuration first
2. Grafana dashboard JSON creation
3. Alert rules
4. Tests (can run in parallel with each other)

### Parallel Opportunities

**Phase 1 (Setup)**: T002-T007 can run in parallel

**Phase 2 (Foundational)**:
- T010-T013 can run in parallel
- T018-T019 can run in parallel

**Phase 3 (US1)**: T025-T026 can run in parallel

**Phase 5 (US3)**: T039-T041 can run in parallel, T045-T046 can run in parallel

**Phase 7 (K8s)**: T051-T059 can ALL run in parallel, T061-T062 can run in parallel

**Phase 8 (Polish)**: T065-T067 can run in parallel

---

## Parallel Example: User Story 1

```bash
# After Foundational phase completes, launch US1 tasks:

# Step 1: Enhanced cache metrics (sequential - depends on each other)
Task: "Enhance CacheMetricsServiceImpl.java with per-namespace gauges"
Task: "Create CustomMetricsRegistrar.java with Redis memory gauges"

# Step 2: Dashboard + Tests (parallel - different files)
Task: "Create cache-overview.json Grafana dashboard"
Task: "Create CustomMetricsRegistrarTest.java"
Task: "Update CacheMetricsServiceTest.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (7 tasks)
2. Complete Phase 2: Foundational (12 tasks) — CRITICAL
3. Complete Phase 3: User Story 1 (7 tasks)
4. **STOP and VALIDATE**: Cache dashboard shows real-time metrics
5. Deploy/demo if ready — administrators get cache visibility immediately

### Incremental Delivery

1. Complete Setup + Foundational → Monitoring stack running (19 tasks)
2. Add User Story 1 (Cache Metrics) → Test → Deploy (MVP!)
3. Add User Story 2 (Log Viz) → Test → Deploy (log search enabled)
4. Add User Story 3 (System Metrics) → Test → Deploy (full observability)
5. Add User Story 4 (Custom Views) → Test → Deploy (role-based dashboards)
6. Add K8s Deployment → Test → Deploy (production-ready)
7. Polish → Final validation

### Parallel Team Strategy

With multiple developers after Foundational phase:
- Developer A: User Story 1 → User Story 4
- Developer B: User Story 2 → Kubernetes manifests
- Developer C: User Story 3 → Polish
- Stories complete and integrate independently

---

## Summary

| Phase | User Story | Tasks | Parallel Tasks |
|-------|------------|-------|----------------|
| 1 | Setup | 7 | 6 |
| 2 | Foundational | 12 | 6 |
| 3 | US1: Cache Metrics (P1) | 7 | 2 |
| 4 | US2: Log Visualization (P2) | 5 | 1 |
| 5 | US3: System Metrics (P3) | 15 | 5 |
| 6 | US4: Custom Views (P3) | 4 | 0 |
| 7 | Kubernetes Deployment | 12 | 9 |
| 8 | Polish | 10 | 3 |
| **Total** | | **72** | **32** |

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks
- [Story] label maps task to specific user story for traceability
- Each user story is independently completable and testable
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- All tests use JUnit 5 with Mockito; integration tests use Testcontainers
- Grafana dashboards are JSON files — no custom frontend code needed
- Monitoring stack must not impact application availability
