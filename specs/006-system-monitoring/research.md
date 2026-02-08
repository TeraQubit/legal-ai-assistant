# Research: System Monitoring & Observability Dashboard

**Feature**: 006-system-monitoring
**Date**: 2026-02-08

## R1: Metrics Exposition Format

**Decision**: Prometheus format via micrometer-registry-prometheus

**Rationale**:
- Spring Boot + Micrometer already in the project (transitive dependency of spring-boot-starter-actuator)
- Adding `micrometer-registry-prometheus` enables `/actuator/prometheus` endpoint automatically
- Prometheus is the de-facto standard for Kubernetes-native monitoring
- Zero custom code required — Micrometer auto-instruments HTTP requests, JVM metrics, cache operations, and database connections

**Alternatives Considered**:
- **InfluxDB**: Requires dedicated time-series database, more complex setup, less Kubernetes-native
- **Datadog/New Relic**: SaaS cost, vendor lock-in, overkill for current scale
- **OpenTelemetry direct**: More flexible but more complex setup; Micrometer already provides what we need

---

## R2: Visualization Platform

**Decision**: Grafana 10.x with pre-provisioned dashboards

**Rationale**:
- Industry standard for Prometheus visualization
- Native Prometheus and Loki data source support
- Supports alerting out-of-the-box (Grafana Alerting replaces custom alert implementation)
- Dashboard-as-code via JSON provisioning — version-controlled, reproducible
- Role-based access control built-in (addresses US4: Custom Dashboard Views)
- Free and open source

**Alternatives Considered**:
- **Custom Spring Boot dashboard**: Significant development effort, maintenance burden, reinventing the wheel
- **Kibana**: Better for logs but requires Elasticsearch (heavier resource footprint)
- **Prometheus UI**: Too basic for production use, no dashboarding

---

## R3: Log Aggregation Platform

**Decision**: Grafana Loki + Promtail

**Rationale**:
- Lightweight alternative to ELK stack (Elasticsearch + Logstash + Kibana)
- Native integration with Grafana (single dashboard for metrics AND logs)
- Promtail collects Docker container logs automatically
- Indexes labels only (not full text), significantly lower resource usage than Elasticsearch
- Application already outputs JSON logs via Logstash encoder — Loki parses these natively
- LogQL query language for filtering by level, component, keyword

**Alternatives Considered**:
- **ELK Stack (Elasticsearch + Logstash + Kibana)**: Much heavier resource footprint (Elasticsearch needs 2GB+ RAM), separate dashboard from Grafana
- **Fluentd + Elasticsearch**: Same Elasticsearch overhead concern
- **CloudWatch/Stackdriver**: Cloud-provider specific, not portable

---

## R4: Alerting Strategy

**Decision**: Grafana Alerting (unified alerting)

**Rationale**:
- Built into Grafana 10.x — no separate Alertmanager deployment needed for basic alerting
- Alert rules defined alongside dashboards (single source of truth)
- Supports notification channels: email, Slack, webhook, PagerDuty
- Alert rules can reference any Prometheus or Loki query
- Satisfies FR-009 without custom Java code

**Alternatives Considered**:
- **Prometheus Alertmanager**: Separate deployment, more complex routing rules, overkill for current needs
- **Custom Java alerting**: Significant development effort, maintenance burden
- **PagerDuty/OpsGenie direct**: Can be added as Grafana notification channel later

---

## R5: LLM Metrics Instrumentation

**Decision**: Custom Micrometer instrumentation in a new `LlmMetricsService`

**Rationale**:
- Spring AI (existing dependency) does not expose detailed LLM metrics to Micrometer automatically
- Need custom counters/timers for: LLM call count, latency, token usage, cache hit/miss
- Micrometer API is straightforward: `Timer`, `Counter`, `Gauge` beans
- Wraps existing service calls with metric recording — minimal code changes

**Implementation Approach**:
- Create `LlmMetricsService` that intercepts agent/chat service calls
- Record: `llm.calls` (counter), `llm.latency` (timer), `llm.tokens` (counter with input/output tags)
- Tag by: model, operation type (chat, analysis, embedding)
- Existing `CachedAgentService` and `CachedChatService` already wrap LLM calls — add metrics there

---

## R6: Cache Metrics Enhancement

**Decision**: Enhance existing `CacheMetricsServiceImpl` + Micrometer auto-instrumentation

**Rationale**:
- Spring Cache + Micrometer already auto-tracks `cache.gets`, `cache.puts`, `cache.evictions`
- Existing `CacheMetricsServiceImpl` reads from MeterRegistry — already works
- Enhancement needed: per-namespace breakdown, memory usage gauge, Redis INFO metrics
- Add `RedisTemplate` call to expose Redis `INFO memory` as Micrometer gauge

**What Exists Already**:
- `CacheMetricsServiceImpl` tracks hits, misses, puts, hit rate
- `RedisHealthIndicator` exposes ping and dbSize
- `CacheAdminController` provides `/api/admin/cache/stats`

**What Needs Enhancement**:
- Per-namespace cache metrics (tag by cache name)
- Redis memory usage gauge (`used_memory`, `maxmemory`)
- Redis connection pool metrics
- Eviction rate tracking

---

## R7: Docker Compose Monitoring Stack

**Decision**: Add Prometheus, Grafana, Loki, Promtail as Docker Compose services

**Rationale**:
- Consistent with existing Docker Compose setup (postgres, redis, app)
- Developers get full monitoring stack locally with `docker-compose up`
- Grafana dashboards auto-provisioned from JSON files in `docker/grafana/dashboards/`
- Prometheus auto-configured to scrape app's `/actuator/prometheus` endpoint

**Resource Estimates**:
- Prometheus: ~200MB RAM, minimal CPU
- Grafana: ~100MB RAM, minimal CPU
- Loki: ~100MB RAM, minimal CPU
- Promtail: ~50MB RAM, minimal CPU
- **Total**: ~450MB additional RAM (within 500MB constraint)

---

## R8: Kubernetes Monitoring Deployment

**Decision**: Add Kubernetes manifests for Prometheus, Grafana, Loki, Promtail

**Rationale**:
- Consistent with existing Kustomize-based deployment (k8s/base + overlays)
- Production environments may use managed services (e.g., Amazon Managed Prometheus) — overlays handle this
- Local overlay includes full stack; production overlay can reference external services

**Kubernetes Resources**:
- Prometheus: StatefulSet + Service + ConfigMap + ServiceAccount + RBAC
- Grafana: Deployment + Service + ConfigMap (dashboard provisioning)
- Loki: StatefulSet + Service + ConfigMap
- Promtail: DaemonSet + ConfigMap + ServiceAccount + RBAC

---

## R9: Security Considerations

**Decision**: Restrict monitoring access via network policies and Grafana auth

**Rationale**:
- Prometheus metrics endpoint (`/actuator/prometheus`) should be accessible only from Prometheus pod
- Grafana dashboard requires authentication (admin/admin default, force password change)
- Log sanitization: ensure no PII, API keys, or tokens appear in logs sent to Loki
- Network policies already exist in k8s/base/networkpolicy.yaml — extend for monitoring

**Implementation**:
- Prometheus endpoint: permit from Prometheus pod IP only (Kubernetes NetworkPolicy)
- Grafana: built-in auth with org-level permissions (admin, editor, viewer roles)
- Log sanitization: existing Logback config; add pattern replacement for sensitive fields
- Docker Compose: monitoring services on internal network only

---

## Summary of Technology Decisions

| Area | Decision | New Dependencies |
|------|----------|-----------------|
| Metrics Backend | Prometheus 2.x | micrometer-registry-prometheus (Maven) |
| Visualization | Grafana 10.x | Docker image: grafana/grafana:10-alpine |
| Log Aggregation | Loki 2.x + Promtail | Docker images: grafana/loki:2-latest, grafana/promtail:2-latest |
| Alerting | Grafana Unified Alerting | None (built into Grafana) |
| LLM Metrics | Custom Micrometer instrumentation | None (Micrometer already available) |
| Cache Enhancement | Enhanced MeterRegistry usage | None |
