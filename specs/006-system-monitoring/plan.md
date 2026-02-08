# Implementation Plan: System Monitoring & Observability Dashboard

**Branch**: `006-system-monitoring` | **Date**: 2026-02-08 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/006-system-monitoring/spec.md`

## Summary

Add comprehensive system monitoring and observability to the legal-ai-assistant application. The implementation leverages existing Spring Boot Actuator and Micrometer foundations, adds Prometheus metrics exposition, deploys Grafana for visualization with pre-built dashboards, and integrates Loki for centralized log aggregation. The approach maximizes use of existing infrastructure (Kubernetes, Docker Compose, structured JSON logging) while adding minimal custom code — primarily configuration, Grafana dashboard definitions, and enhanced Micrometer instrumentation for LLM and cache-specific metrics.

## Technical Context

**Language/Version**: Java 25 (existing project) + Spring Boot 3.5.9-SNAPSHOT
**Primary Dependencies**: Spring Boot Actuator (existing), Micrometer (existing, transitive), micrometer-registry-prometheus (new), Grafana 10.x (new), Prometheus 2.x (new), Loki 2.x (new), Promtail (new)
**Storage**: Prometheus TSDB for metrics (15-day default retention), Loki for logs (30-day retention)
**Testing**: JUnit 5, Mockito, Testcontainers (existing pattern)
**Target Platform**: Linux server, Kubernetes (existing), Docker Compose (existing)
**Project Type**: Single Spring Boot web application with external monitoring stack
**Performance Goals**: <5% CPU overhead from monitoring, dashboard loads <3s, metric scrape interval 15s
**Constraints**: <500MB additional memory for monitoring stack, monitoring must not impact application availability
**Scale/Scope**: Single application instance initially, scalable to multi-instance with shared Prometheus/Grafana

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution is not yet configured for this project (template placeholders only). No gates to enforce.

**Post-Phase 1 Re-check**: N/A — no constitution constraints defined.

## Project Structure

### Documentation (this feature)

```text
specs/006-system-monitoring/
├── plan.md              # This file
├── research.md          # Phase 0: Technology decisions
├── data-model.md        # Phase 1: Metric entities and relationships
├── quickstart.md        # Phase 1: Validation checklist
├── contracts/           # Phase 1: API contracts for metrics endpoints
│   └── metrics-api.md   # Prometheus and admin metrics endpoints
└── tasks.md             # Phase 2 output (/speckit.tasks command)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── config/
│   └── MetricsConfig.java                    # Micrometer + Prometheus configuration
├── cache/
│   ├── CacheMetricsServiceImpl.java          # MODIFY: enhanced cache metrics
│   └── RedisHealthIndicator.java             # MODIFY: enhanced health details
└── metrics/                                  # NEW package
    ├── LlmMetricsService.java                # LLM API call instrumentation
    ├── QueryMetricsService.java              # Query pattern tracking
    └── CustomMetricsRegistrar.java           # Register custom gauges/counters

src/main/resources/
├── application.properties                    # MODIFY: add Prometheus endpoint
└── application-docker.properties             # MODIFY: Docker-specific metrics config

src/test/java/com/advansys/legal_ai_assistant/
├── metrics/
│   ├── LlmMetricsServiceTest.java
│   ├── QueryMetricsServiceTest.java
│   └── CustomMetricsRegistrarTest.java
└── integration/
    └── MetricsIntegrationTest.java           # Prometheus endpoint validation

docker-compose.yml                            # MODIFY: add Prometheus, Grafana, Loki, Promtail
docker/
├── prometheus/
│   └── prometheus.yml                        # Prometheus scrape configuration
├── grafana/
│   ├── provisioning/
│   │   ├── datasources/
│   │   │   └── datasources.yml              # Auto-provision Prometheus + Loki
│   │   └── dashboards/
│   │       └── dashboards.yml               # Dashboard provisioning config
│   └── dashboards/
│       ├── cache-overview.json               # Cache metrics dashboard
│       ├── application-overview.json         # Request/response metrics
│       ├── llm-metrics.json                  # LLM API usage dashboard
│       └── system-overview.json              # JVM, CPU, memory metrics
└── loki/
    └── loki-config.yml                       # Loki storage and retention config
docker/promtail/
    └── promtail-config.yml                   # Log collection from Docker containers

k8s/base/
├── prometheus-deployment.yaml                # Prometheus StatefulSet
├── prometheus-service.yaml                   # Prometheus Service
├── prometheus-configmap.yaml                 # Prometheus configuration
├── grafana-deployment.yaml                   # Grafana Deployment
├── grafana-service.yaml                      # Grafana Service
├── grafana-configmap.yaml                    # Grafana provisioning
├── loki-deployment.yaml                      # Loki StatefulSet
├── loki-service.yaml                         # Loki Service
├── promtail-daemonset.yaml                   # Promtail DaemonSet
└── kustomization.yaml                        # MODIFY: include new resources
```

**Structure Decision**: Extends existing single Spring Boot project structure. Monitoring stack (Prometheus, Grafana, Loki, Promtail) deployed as separate containers alongside the application. No frontend code needed — Grafana provides the dashboard UI. Minimal Java code additions: primarily configuration and metric instrumentation services in a new `metrics/` package.

## Complexity Tracking

No constitution violations to justify.
