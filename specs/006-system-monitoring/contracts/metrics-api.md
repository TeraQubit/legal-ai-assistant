# API Contracts: Metrics & Monitoring Endpoints

**Feature**: 006-system-monitoring
**Date**: 2026-02-08

## Prometheus Metrics Endpoint

### GET /actuator/prometheus

**Description**: Exposes all application metrics in Prometheus text exposition format. Scraped by Prometheus at configured interval (15s).

**Authentication**: None (restricted by network policy to Prometheus pod only)

**Response Format**: `text/plain; version=0.0.4; charset=utf-8`

**Example Response** (truncated):
```
# HELP cache_gets_total Total cache get operations
# TYPE cache_gets_total counter
cache_gets_total{cache="chat",result="hit"} 1523.0
cache_gets_total{cache="chat",result="miss"} 342.0
cache_gets_total{cache="analysis",result="hit"} 89.0
cache_gets_total{cache="analysis",result="miss"} 12.0

# HELP llm_calls_total Total LLM API calls
# TYPE llm_calls_total counter
llm_calls_total{model="gpt-4",operation="chat"} 456.0
llm_calls_total{model="gpt-4",operation="analysis"} 78.0

# HELP llm_call_duration_seconds LLM call latency
# TYPE llm_call_duration_seconds histogram
llm_call_duration_seconds_bucket{model="gpt-4",operation="chat",le="0.5"} 12.0
llm_call_duration_seconds_bucket{model="gpt-4",operation="chat",le="1.0"} 89.0
llm_call_duration_seconds_bucket{model="gpt-4",operation="chat",le="5.0"} 445.0

# HELP redis_memory_used_bytes Redis used memory
# TYPE redis_memory_used_bytes gauge
redis_memory_used_bytes 52428800.0
```

---

## Existing Endpoints (unchanged)

### GET /actuator/health

**Description**: Application health status including Redis and database.

**Authentication**: None (public)

**Response**:
```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "redis": {
      "status": "UP",
      "details": {
        "ping": "PONG",
        "keyCount": 42,
        "cacheStats": {
          "hits": 1523,
          "misses": 342,
          "puts": 890,
          "hitRate": 0.82,
          "missRate": 0.18
        }
      }
    }
  }
}
```

### GET /api/admin/cache/stats

**Description**: Cache statistics summary.

**Authentication**: ADMIN role required

**Response**:
```json
{
  "hits": 1523,
  "misses": 342,
  "puts": 890,
  "hitRate": 0.82,
  "missRate": 0.18
}
```

### POST /api/admin/cache/invalidate/{namespace}

**Description**: Invalidate all entries in a cache namespace.

**Authentication**: ADMIN role required

**Path Parameters**: `namespace` — one of: SESSION, CHAT, ANALYSIS, EMBEDDING, QUERY, DOCUMENT, LOCK

**Response**: `202 Accepted`

---

## Grafana Access

### Grafana UI

**URL (Docker Compose)**: http://localhost:3000
**URL (Kubernetes)**: Exposed via Ingress/NodePort (configurable)

**Default Credentials**: admin / admin (force password change on first login)

**Pre-provisioned Dashboards**:
- Cache Overview
- Application Overview
- LLM Metrics
- System Overview

**Pre-provisioned Data Sources**:
- Prometheus: http://prometheus:9090
- Loki: http://loki:3100

---

## Prometheus Access

### Prometheus UI

**URL (Docker Compose)**: http://localhost:9090
**URL (Kubernetes)**: Internal only (no external access by default)

**Scrape Configuration**:
```yaml
scrape_configs:
  - job_name: 'legal-ai-app'
    metrics_path: '/actuator/prometheus'
    scrape_interval: 15s
    static_configs:
      - targets: ['app:8080']  # Docker Compose
```

---

## Loki Log Query Examples (LogQL)

```logql
# All error logs from the application
{app="legal-ai-assistant"} |= "ERROR"

# Cache-related logs
{app="legal-ai-assistant"} | json | logger_name=~".*cache.*"

# Logs for specific correlation ID
{app="legal-ai-assistant"} | json | correlationId="bfb7101f-2c4f-4dbe-9592-ba6b5bee5099"

# Error rate over time
sum(rate({app="legal-ai-assistant"} | json | level="ERROR" [5m]))
```
