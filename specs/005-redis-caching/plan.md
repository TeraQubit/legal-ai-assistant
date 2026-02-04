# Implementation Plan: Redis Caching Layer

**Branch**: `005-redis-caching` | **Date**: 2026-02-04 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/005-redis-caching/spec.md`

## Summary

Add a distributed caching layer using Redis to improve performance for repeated queries, enable stateless session management across multiple application instances, and reduce LLM API costs by caching frequently requested responses. The implementation will leverage Spring Boot's cache abstraction, Spring Session for distributed sessions, and implement graceful degradation when Redis is unavailable.

## Technical Context

**Language/Version**: Java 25 (existing project)
**Primary Dependencies**: Spring Boot 3.5.x, Spring Data Redis, Spring Session Redis, Spring Cache, Lettuce (Redis client)
**Storage**: PostgreSQL 16 with pgvector (existing), Redis 7.x (new)
**Testing**: JUnit 5, Mockito, Testcontainers (with Redis container)
**Target Platform**: Linux containers (Docker, Kubernetes)
**Project Type**: Single Spring Boot web application
**Performance Goals**: <100ms for cache hits (vs 2-5s uncached), 40% reduction in LLM API calls
**Constraints**: Graceful degradation when Redis unavailable, <2GB memory for development, <8GB for production
**Scale/Scope**: Support 50% more concurrent users without additional application instances

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The constitution template has not been customized for this project. Standard software engineering best practices apply:

- ✅ **Testability**: All cache operations will be unit tested with Mockito mocks and integration tested with Testcontainers
- ✅ **Observability**: Cache metrics will be exposed via Micrometer/Actuator
- ✅ **Simplicity**: Using Spring Boot's existing cache abstraction rather than custom implementation
- ✅ **Graceful Degradation**: System continues to function when Redis is unavailable

## Project Structure

### Documentation (this feature)

```text
specs/005-redis-caching/
├── plan.md              # This file
├── research.md          # Phase 0 output - technology decisions
├── data-model.md        # Phase 1 output - cache key structures
├── quickstart.md        # Phase 1 output - setup and testing guide
├── contracts/           # Phase 1 output - N/A (internal feature)
└── tasks.md             # Phase 2 output (/speckit.tasks command)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── config/
│   ├── RedisConfig.java              # NEW: Redis connection and cache manager
│   └── SessionConfig.java            # NEW: Spring Session Redis config
├── cache/                             # NEW: Cache abstraction layer
│   ├── CacheNames.java               # Cache namespace constants
│   ├── CacheKeyGenerator.java        # Custom key generation
│   ├── RedisCacheService.java        # Cache operations with fallback
│   └── CacheMetricsService.java      # Cache statistics and health
├── service/
│   └── [existing services]           # Add @Cacheable annotations
└── ...

src/main/resources/
├── application.properties            # Add Redis configuration
└── application-docker.properties     # Add Redis Docker config

src/test/java/com/advansys/legal_ai_assistant/
├── cache/
│   ├── RedisCacheServiceTest.java    # Unit tests
│   └── CacheIntegrationTest.java     # Integration tests with Testcontainers
└── ...

docker-compose.yml                     # Add Redis service
k8s/base/
├── redis-deployment.yaml             # NEW: Redis Kubernetes deployment
├── redis-service.yaml                # NEW: Redis service
├── redis-configmap.yaml              # NEW: Redis configuration
└── kustomization.yaml                # Update with Redis resources
```

**Structure Decision**: Extending existing Spring Boot monolith with new `cache/` package for cache-specific components. Redis configuration added to existing `config/` package. Infrastructure updated in both Docker Compose and Kubernetes manifests.

## Complexity Tracking

> No constitution violations - using standard Spring Boot patterns
