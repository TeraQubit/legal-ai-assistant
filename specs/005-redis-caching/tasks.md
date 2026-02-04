# Tasks: Redis Caching Layer

**Input**: Design documents from `/specs/005-redis-caching/`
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
- **New package**: `cache/` within the backend paths

---

## Phase 1: Setup (Dependencies & Configuration)

**Purpose**: Add Redis dependencies and prepare infrastructure configuration

- [x] T001 Add spring-boot-starter-data-redis dependency to pom.xml
- [x] T002 [P] Add spring-session-data-redis dependency to pom.xml
- [x] T003 [P] Add spring-boot-starter-cache dependency to pom.xml
- [x] T004 [P] Add testcontainers redis dependency (scope: test) to pom.xml
- [x] T005 Create cache package directory at src/main/java/com/advansys/legal_ai_assistant/cache/
- [x] T006 Add Redis service to docker-compose.yml with redis:7-alpine image

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core Redis configuration and cache infrastructure that MUST be complete before ANY user story can be implemented

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Redis Configuration

- [x] T007 Add Redis connection properties to src/main/resources/application.properties (REDIS_HOST, REDIS_PORT, REDIS_PASSWORD, etc.)
- [x] T008 [P] Add Redis Docker profile configuration to src/main/resources/application-docker.properties
- [x] T009 Create RedisConfig.java with RedisTemplate and connection factory in src/main/java/com/advansys/legal_ai_assistant/config/RedisConfig.java
- [x] T010 Add @EnableCaching annotation and RedisCacheManager configuration to RedisConfig.java
- [x] T011 Configure JSON serialization for Redis cache values in RedisConfig.java

### Cache Abstraction Layer

- [x] T012 [P] Create CacheNames.java constants class in src/main/java/com/advansys/legal_ai_assistant/cache/CacheNames.java
- [x] T013 [P] Create CacheKeyGenerator interface in src/main/java/com/advansys/legal_ai_assistant/cache/CacheKeyGenerator.java
- [x] T014 [P] Create CacheConfig record for cache configuration in src/main/java/com/advansys/legal_ai_assistant/cache/CacheConfig.java
- [x] T015 Create DefaultCacheKeyGenerator implementation in src/main/java/com/advansys/legal_ai_assistant/cache/DefaultCacheKeyGenerator.java
- [x] T016 Create RedisCacheService interface in src/main/java/com/advansys/legal_ai_assistant/cache/RedisCacheService.java
- [x] T017 Create RedisCacheServiceImpl with graceful degradation in src/main/java/com/advansys/legal_ai_assistant/cache/RedisCacheServiceImpl.java

### Kubernetes Infrastructure

- [x] T018 [P] Create k8s/base/redis-deployment.yaml with Redis StatefulSet
- [x] T019 [P] Create k8s/base/redis-service.yaml with headless Service
- [x] T020 [P] Create k8s/base/redis-configmap.yaml with Redis configuration
- [x] T021 Update k8s/base/kustomization.yaml to include Redis resources
- [x] T022 [P] Update k8s/overlays/local/kustomization.yaml with Redis patches for local development
- [x] T023 [P] Update k8s/overlays/production/kustomization.yaml with Redis patches for production (external managed service)

### Foundation Tests

- [x] T024 [P] Create RedisCacheServiceTest.java with mocked RedisTemplate in src/test/java/com/advansys/legal_ai_assistant/cache/RedisCacheServiceTest.java
- [x] T025 [P] Create CacheKeyGeneratorTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CacheKeyGeneratorTest.java

**Checkpoint**: Foundation ready - user story implementation can begin

---

## Phase 3: User Story 1 - Fast Repeated Query Responses (Priority: P1) 🎯 MVP

**Goal**: Cache chat message responses and contract analysis results for instant retrieval on repeated queries

**Independent Test**: User asks a question, system responds in 3 seconds. Same user asks the exact same question - system responds in under 100ms from cache.

### Cache Entry Models for User Story 1

- [x] T026 [P] [US1] Create ChatCacheEntry record in src/main/java/com/advansys/legal_ai_assistant/cache/model/ChatCacheEntry.java
- [x] T027 [P] [US1] Create AnalysisCacheEntry record in src/main/java/com/advansys/legal_ai_assistant/cache/model/AnalysisCacheEntry.java
- [x] T028 [P] [US1] Create QueryCacheEntry record in src/main/java/com/advansys/legal_ai_assistant/cache/model/QueryCacheEntry.java

### Chat Response Caching for User Story 1

- [x] T029 [US1] Create CachedChatService wrapper in src/main/java/com/advansys/legal_ai_assistant/cache/CachedChatService.java
- [x] T030 [US1] Implement cache lookup with message hash in CachedChatService.java
- [x] T031 [US1] Implement cache population on cache miss in CachedChatService.java
- [x] T032 [US1] Update ChatController to use CachedChatService in src/main/java/com/advansys/legal_ai_assistant/controller/ChatController.java

### Analysis Result Caching for User Story 1

- [x] T033 [US1] Create CachedAnalysisService wrapper in src/main/java/com/advansys/legal_ai_assistant/cache/CachedAnalysisService.java
- [x] T034 [US1] Implement cache lookup by documentId and analysisType in CachedAnalysisService.java
- [x] T035 [US1] Implement cache population for analysis results in CachedAnalysisService.java
- [x] T036 [US1] Update ContractAnalysisController to use CachedAnalysisService in src/main/java/com/advansys/legal_ai_assistant/controller/ContractAnalysisController.java

### Tests for User Story 1

- [x] T037 [P] [US1] Create CachedChatServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CachedChatServiceTest.java
- [x] T038 [P] [US1] Create CachedAnalysisServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CachedAnalysisServiceTest.java
- [x] T039 [US1] Create CacheIntegrationTest.java with Testcontainers in src/test/java/com/advansys/legal_ai_assistant/integration/CacheIntegrationTest.java

**Checkpoint**: User Story 1 complete - repeated queries return from cache instantly

---

## Phase 4: User Story 2 - Session State Persistence (Priority: P1)

**Goal**: Store user sessions in Redis to enable stateless application instances and survive restarts

**Independent Test**: User logs in to instance A, their request is routed to instance B - session is valid and user remains authenticated.

### Session Configuration for User Story 2

- [x] T040 [US2] Create SessionConfig.java with @EnableRedisHttpSession in src/main/java/com/advansys/legal_ai_assistant/config/SessionConfig.java
- [x] T041 [US2] Configure session namespace prefix for environment isolation in SessionConfig.java
- [x] T042 [US2] Add spring.session.store-type=redis to application.properties
- [x] T043 [US2] Configure session timeout to match existing 30-minute setting in SessionConfig.java

### Session Serialization for User Story 2

- [x] T044 [US2] Ensure all session-stored objects implement Serializable (SessionDocument, AnalysisJob references)
- [x] T045 [US2] Configure Jackson serializer for session attributes in SessionConfig.java

### Tests for User Story 2

- [x] T046 [P] [US2] Create SessionPersistenceTest.java in src/test/java/com/advansys/legal_ai_assistant/integration/SessionPersistenceTest.java
- [x] T047 [US2] Add multi-instance session test to SessionPersistenceTest.java (simulates load balancer routing)

**Checkpoint**: User Story 2 complete - sessions persist across application restarts and instances

---

## Phase 5: User Story 3 - Improved LLM Response Performance (Priority: P2)

**Goal**: Cache common legal query responses to reduce LLM API costs and latency

**Independent Test**: Monitor LLM API call count - identical queries within TTL period do not trigger additional API calls.

### Cache Stampede Protection for User Story 3

- [x] T048 [P] [US3] Create DistributedLockService interface in src/main/java/com/advansys/legal_ai_assistant/cache/DistributedLockService.java
- [x] T049 [US3] Create RedisDistributedLockService implementation in src/main/java/com/advansys/legal_ai_assistant/cache/RedisDistributedLockService.java
- [x] T050 [US3] Implement tryLock with Redis SETNX in RedisDistributedLockService.java
- [x] T051 [US3] Implement unlock with Lua script for atomic release in RedisDistributedLockService.java
- [x] T052 [US3] Implement executeWithLock for convenient lock management in RedisDistributedLockService.java

### LLM Response Caching for User Story 3

- [x] T053 [US3] Create CachedAgentService wrapper in src/main/java/com/advansys/legal_ai_assistant/cache/CachedAgentService.java
- [x] T054 [US3] Implement query hash generation for cache key in CachedAgentService.java
- [x] T055 [US3] Implement cache-aside pattern with lock protection in CachedAgentService.java
- [x] T056 [US3] Update AgentOrchestratorService to use CachedAgentService in src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java

### Tests for User Story 3

- [x] T057 [P] [US3] Create DistributedLockServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/DistributedLockServiceTest.java
- [x] T058 [P] [US3] Create CachedAgentServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CachedAgentServiceTest.java
- [x] T059 [US3] Add cache stampede test to CacheIntegrationTest.java

**Checkpoint**: User Story 3 complete - common queries served from cache, LLM API costs reduced

---

## Phase 6: User Story 4 - Efficient Document Retrieval (Priority: P2)

**Goal**: Cache vector embeddings, document chunks, and metadata to reduce database load

**Independent Test**: User queries a document - first query takes 500ms (database), subsequent queries take under 50ms (cache).

### Document Cache Models for User Story 4

- [x] T060 [P] [US4] Create EmbeddingCacheEntry record in src/main/java/com/advansys/legal_ai_assistant/cache/model/EmbeddingCacheEntry.java
- [x] T061 [P] [US4] Create DocumentMetadataCacheEntry record in src/main/java/com/advansys/legal_ai_assistant/cache/model/DocumentMetadataCacheEntry.java

### Document Caching for User Story 4

- [x] T062 [US4] Create CachedDocumentService wrapper in src/main/java/com/advansys/legal_ai_assistant/cache/CachedDocumentService.java
- [x] T063 [US4] Implement embedding cache lookup and population in CachedDocumentService.java
- [x] T064 [US4] Implement document metadata caching in CachedDocumentService.java
- [x] T065 [US4] Update SessionDocumentRetrievalService to use CachedDocumentService in src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentRetrievalService.java

### Cache Invalidation for User Story 4

- [x] T066 [US4] Create CacheInvalidationService in src/main/java/com/advansys/legal_ai_assistant/cache/CacheInvalidationService.java
- [x] T067 [US4] Implement document deletion cache invalidation in CacheInvalidationService.java
- [x] T068 [US4] Add cache invalidation call to SessionDocumentController.deleteDocument in src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java

### Tests for User Story 4

- [x] T069 [P] [US4] Create CachedDocumentServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CachedDocumentServiceTest.java
- [x] T070 [P] [US4] Create CacheInvalidationServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CacheInvalidationServiceTest.java
- [x] T071 [US4] Add cache invalidation integration test to CacheIntegrationTest.java

**Checkpoint**: User Story 4 complete - document retrieval served from cache, database load reduced

---

## Phase 7: User Story 5 - Cache Observability and Management (Priority: P3)

**Goal**: Expose cache metrics via actuator health endpoints for monitoring

**Independent Test**: Administrator views cache metrics dashboard - sees hit rate, miss rate, and memory usage statistics.

### Cache Metrics for User Story 5

- [x] T072 [P] [US5] Create CacheStatistics record in src/main/java/com/advansys/legal_ai_assistant/cache/model/CacheStatistics.java
- [x] T073 [P] [US5] Create CacheHealth record in src/main/java/com/advansys/legal_ai_assistant/cache/model/CacheHealth.java
- [x] T074 [US5] Create CacheMetricsService interface in src/main/java/com/advansys/legal_ai_assistant/cache/CacheMetricsService.java
- [x] T075 [US5] Create CacheMetricsServiceImpl with Micrometer integration in src/main/java/com/advansys/legal_ai_assistant/cache/CacheMetricsServiceImpl.java

### Health Endpoint Integration for User Story 5

- [x] T076 [US5] Create RedisHealthIndicator in src/main/java/com/advansys/legal_ai_assistant/cache/RedisHealthIndicator.java
- [x] T077 [US5] Configure cache metrics exposure in actuator configuration in application.properties
- [x] T078 [US5] Add cache statistics to /actuator/health endpoint via RedisHealthIndicator

### Admin Operations for User Story 5

- [x] T079 [US5] Create CacheAdminController with cache invalidation endpoints in src/main/java/com/advansys/legal_ai_assistant/controller/CacheAdminController.java
- [x] T080 [US5] Implement POST /api/admin/cache/invalidate/{namespace} endpoint in CacheAdminController.java
- [x] T081 [US5] Implement GET /api/admin/cache/stats endpoint in CacheAdminController.java
- [x] T082 [US5] Secure admin endpoints with ADMIN role in SecurityConfig.java

### Tests for User Story 5

- [x] T083 [P] [US5] Create CacheMetricsServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/cache/CacheMetricsServiceTest.java
- [x] T084 [P] [US5] Create CacheAdminControllerTest.java in src/test/java/com/advansys/legal_ai_assistant/controller/CacheAdminControllerTest.java
- [x] T085 [US5] Add health endpoint test to CacheIntegrationTest.java

**Checkpoint**: User Story 5 complete - cache metrics available via actuator, admin can manage cache

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Graceful degradation, logging, and final validation

### Graceful Degradation

- [x] T086 Implement circuit breaker pattern for Redis failures in RedisCacheServiceImpl.java
- [x] T087 Add fallback behavior when Redis is unavailable across all cached services
- [x] T088 Add structured logging for cache operations (hits, misses, failures)

### Documentation & Validation

- [x] T089 [P] Update README.md with Redis configuration documentation
- [x] T090 [P] Update DEPLOYMENT.md with Redis deployment instructions
- [x] T091 Run quickstart.md validation checklist for all user stories
- [x] T092 Run all unit tests and verify passing
- [x] T093 Run integration tests with Testcontainers

### Performance Validation

- [x] T094 Validate cache hit performance (<100ms for repeated queries)
- [x] T095 Validate graceful degradation (no errors when Redis unavailable)

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Setup) ──────────────────────────────────────────────────┐
                                                                   │
Phase 2 (Foundational) ───────────────────────────────────────────┤
         │                                                         │
         ├──► Phase 3 (US1: Query Caching) ──┬──► Phase 8 (Polish)│
         │                                    │                    │
         ├──► Phase 4 (US2: Sessions) ───────┤                    │
         │                                    │                    │
         ├──► Phase 5 (US3: LLM Caching) ────┤                    │
         │                                    │                    │
         ├──► Phase 6 (US4: Documents) ──────┤                    │
         │                                    │                    │
         └──► Phase 7 (US5: Observability) ──┘                    │
                                                                   │
                                        All phases complete ◄──────┘
```

### User Story Dependencies

| User Story | Depends On | Can Parallel With |
|------------|------------|-------------------|
| US1 (Query Caching) | Foundational | US2, US3, US4, US5 |
| US2 (Sessions) | Foundational | US1, US3, US4, US5 |
| US3 (LLM Caching) | Foundational | US1, US2, US4, US5 |
| US4 (Documents) | Foundational | US1, US2, US3, US5 |
| US5 (Observability) | Foundational | US1, US2, US3, US4 |

### Within Each User Story

1. Cache entry models first (all [P] models in parallel)
2. Service implementation
3. Controller integration
4. Tests (can run in parallel with each other)

### Parallel Opportunities

**Phase 1 (Setup)**: T002, T003, T004 can run in parallel

**Phase 2 (Foundational)**:
- T008, T012-T14 can run in parallel
- T018-T20, T022-T23 can run in parallel
- T024-T25 can run in parallel

**Phase 3 (US1)**: T026-T28 can run in parallel, T037-T38 can run in parallel

**Phase 4 (US2)**: T046 can run in parallel with implementation

**Phase 5 (US3)**: T048 can run in parallel with models, T057-T58 can run in parallel

**Phase 6 (US4)**: T060-T61 can run in parallel, T069-T70 can run in parallel

**Phase 7 (US5)**: T072-T73 can run in parallel, T083-T84 can run in parallel

**Phase 8 (Polish)**: T089-T90 can run in parallel

---

## Parallel Example: User Story 1

```bash
# Launch all cache entry models in parallel (T026-T028):
Task: "Create ChatCacheEntry record in src/.../cache/model/ChatCacheEntry.java"
Task: "Create AnalysisCacheEntry record in src/.../cache/model/AnalysisCacheEntry.java"
Task: "Create QueryCacheEntry record in src/.../cache/model/QueryCacheEntry.java"

# After models complete, launch tests in parallel with service implementation:
Task: "Create CachedChatServiceTest.java in src/test/.../cache/CachedChatServiceTest.java"
Task: "Create CachedAnalysisServiceTest.java in src/test/.../cache/CachedAnalysisServiceTest.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (6 tasks)
2. Complete Phase 2: Foundational (19 tasks) - CRITICAL
3. Complete Phase 3: User Story 1 (14 tasks)
4. **STOP and VALIDATE**: Test that repeated queries return from cache
5. Deploy/demo if ready - users get instant responses for repeated queries

### Incremental Delivery

1. Complete Setup + Foundational → Foundation ready (25 tasks)
2. Add User Story 1 (Query Caching) → Test → Deploy (MVP!)
3. Add User Story 2 (Sessions) → Test → Deploy (multi-instance ready)
4. Add User Story 3 (LLM Caching) → Test → Deploy (API cost savings)
5. Add User Story 4 (Documents) → Test → Deploy (database load reduction)
6. Add User Story 5 (Observability) → Test → Deploy (production monitoring)

### Parallel Team Strategy

With multiple developers after Foundational phase:
- Developer A: User Story 1 → User Story 3
- Developer B: User Story 2 → User Story 4
- Developer C: User Story 5 → Polish
- Stories complete and integrate independently

---

## Summary

| Phase | User Story | Tasks | Parallel Tasks |
|-------|------------|-------|----------------|
| 1 | Setup | 6 | 3 |
| 2 | Foundational | 19 | 11 |
| 3 | US1: Query Caching (P1) | 14 | 5 |
| 4 | US2: Sessions (P1) | 8 | 1 |
| 5 | US3: LLM Caching (P2) | 12 | 3 |
| 6 | US4: Documents (P2) | 12 | 4 |
| 7 | US5: Observability (P3) | 14 | 4 |
| 8 | Polish | 10 | 2 |
| **Total** | | **95** | **33** |

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks
- [Story] label maps task to specific user story for traceability
- Each user story is independently completable and testable
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- All tests use JUnit 5 with Mockito; integration tests use Testcontainers with Redis
- Graceful degradation is critical - system must work without Redis
