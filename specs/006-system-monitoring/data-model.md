# Data Model: System Monitoring & Observability Dashboard

**Feature**: 006-system-monitoring
**Date**: 2026-02-08

## Overview

This feature does NOT introduce new application database entities. All monitoring data is stored in external systems:
- **Metrics**: Prometheus TSDB (time-series database)
- **Logs**: Loki (log aggregation)
- **Dashboards**: Grafana (configuration stored in provisioned JSON files)

The data model below describes the metric and log structures exposed by the application and consumed by the monitoring stack.

---

## Prometheus Metrics (exposed by application)

### Cache Metrics

| Metric Name | Type | Tags | Description |
|-------------|------|------|-------------|
| `cache_gets_total` | Counter | `cache`, `result` (hit/miss) | Total cache get operations per namespace |
| `cache_puts_total` | Counter | `cache` | Total cache put operations per namespace |
| `cache_evictions_total` | Counter | `cache` | Total cache evictions per namespace |
| `cache_size` | Gauge | `cache` | Current number of entries per namespace |
| `redis_memory_used_bytes` | Gauge | - | Redis used memory in bytes |
| `redis_memory_max_bytes` | Gauge | - | Redis max memory configuration |
| `redis_connected_clients` | Gauge | - | Number of connected Redis clients |
| `redis_keys_total` | Gauge | `db` | Total keys in Redis database |

### HTTP Request Metrics (auto-instrumented by Micrometer)

| Metric Name | Type | Tags | Description |
|-------------|------|------|-------------|
| `http_server_requests_seconds` | Timer | `method`, `uri`, `status`, `outcome` | Request duration histogram |
| `http_server_requests_active` | Gauge | - | Currently active requests |

### LLM API Metrics (custom instrumentation)

| Metric Name | Type | Tags | Description |
|-------------|------|------|-------------|
| `llm_calls_total` | Counter | `model`, `operation` (chat/analysis/embedding) | Total LLM API calls |
| `llm_call_duration_seconds` | Timer | `model`, `operation` | LLM call latency histogram |
| `llm_tokens_total` | Counter | `model`, `direction` (input/output) | Token usage |
| `llm_cache_hits_total` | Counter | `operation` | LLM responses served from cache |
| `llm_cache_misses_total` | Counter | `operation` | LLM responses requiring API call |
| `llm_errors_total` | Counter | `model`, `error_type` | LLM API errors |

### Query/Analysis Metrics (custom instrumentation)

| Metric Name | Type | Tags | Description |
|-------------|------|------|-------------|
| `query_total` | Counter | `type` (chat/analysis/document) | Total user queries |
| `query_duration_seconds` | Timer | `type`, `cached` (true/false) | Query processing time |
| `analysis_jobs_total` | Counter | `type`, `status` (completed/failed) | Contract analysis jobs |
| `document_uploads_total` | Counter | - | Document upload count |
| `document_embeddings_total` | Counter | - | Embedding operations |
| `document_embedding_duration_seconds` | Timer | - | Embedding processing time |

### JVM & System Metrics (auto-instrumented by Micrometer)

| Metric Name | Type | Description |
|-------------|------|-------------|
| `jvm_memory_used_bytes` | Gauge | JVM memory usage by area (heap/non-heap) |
| `jvm_memory_max_bytes` | Gauge | JVM maximum memory |
| `jvm_gc_pause_seconds` | Timer | GC pause duration |
| `jvm_threads_live` | Gauge | Current live thread count |
| `system_cpu_usage` | Gauge | System CPU usage (0-1) |
| `process_cpu_usage` | Gauge | Process CPU usage (0-1) |
| `disk_total_bytes` | Gauge | Total disk space |
| `disk_free_bytes` | Gauge | Free disk space |

### Database Metrics (auto-instrumented by Micrometer + HikariCP)

| Metric Name | Type | Tags | Description |
|-------------|------|------|-------------|
| `hikaricp_connections_active` | Gauge | `pool` | Active database connections |
| `hikaricp_connections_idle` | Gauge | `pool` | Idle database connections |
| `hikaricp_connections_pending` | Gauge | `pool` | Pending connection requests |
| `hikaricp_connections_timeout_total` | Counter | `pool` | Connection timeout count |

---

## Log Entry Structure (JSON)

Existing Logback JSON format (already in production):

```json
{
  "@timestamp": "2026-02-08T10:30:00.000Z",
  "@version": "1",
  "message": "Cache hit for key: legal-ai:cache:chat:abc123",
  "logger_name": "com.advansys.legal_ai_assistant.cache.RedisCacheServiceImpl",
  "thread_name": "http-nio-8080-exec-1",
  "level": "DEBUG",
  "level_value": 10000,
  "app": "legal-ai-assistant",
  "correlationId": "bfb7101f-2c4f-4dbe-9592-ba6b5bee5099"
}
```

**Loki Labels** (indexed for fast filtering):
- `app`: Application name (e.g., `legal-ai-assistant`)
- `level`: Log level (INFO, WARN, ERROR, DEBUG)
- `container`: Docker container name
- `job`: Promtail job name

**Loki Parsed Fields** (extracted from JSON, queryable via LogQL):
- `logger_name`: Java class that produced the log
- `thread_name`: Thread context
- `correlationId`: Request correlation ID
- `message`: Log message text

---

## Grafana Dashboard Definitions

### Dashboard: Cache Overview (`cache-overview.json`)

**Panels**:
1. Cache Hit Rate (%) — time series, per namespace
2. Cache Hits vs Misses — stacked bar chart
3. Cache Memory Usage — gauge (current vs max)
4. Cache Entry Count — stat panel per namespace
5. Cache Eviction Rate — time series
6. Redis Connection Pool — stat panel

### Dashboard: Application Overview (`application-overview.json`)

**Panels**:
1. Request Rate (req/s) — time series by endpoint
2. Response Time Percentiles (p50, p95, p99) — time series
3. Error Rate (%) — time series
4. HTTP Status Distribution — pie chart
5. Active Requests — gauge
6. Top Endpoints by Latency — table

### Dashboard: LLM Metrics (`llm-metrics.json`)

**Panels**:
1. LLM Call Rate — time series by operation type
2. LLM Latency — histogram (p50, p95, p99)
3. Token Usage — stacked bar (input vs output)
4. Cache Effectiveness — hit rate gauge
5. Error Rate — time series by error type
6. Cost Estimate — stat panel (based on token usage)

### Dashboard: System Overview (`system-overview.json`)

**Panels**:
1. CPU Usage — time series (system + process)
2. JVM Memory — stacked area (heap + non-heap)
3. GC Pauses — time series
4. Thread Count — time series
5. Database Connection Pool — stat panels
6. Disk Usage — gauge

---

## Alert Rules (Grafana Alerting)

| Alert Name | Condition | Severity | Notification |
|------------|-----------|----------|-------------|
| High Cache Miss Rate | cache hit rate < 50% for 5min | Warning | Default channel |
| Redis Down | redis health check fails for 1min | Critical | Default channel |
| High Error Rate | HTTP 5xx rate > 5% for 5min | Critical | Default channel |
| High Response Time | p95 latency > 5s for 5min | Warning | Default channel |
| High Memory Usage | JVM heap > 85% for 10min | Warning | Default channel |
| LLM API Errors | LLM error rate > 10% for 5min | Critical | Default channel |
| Database Pool Exhausted | active connections = max for 2min | Critical | Default channel |

---

## Data Retention

| System | Retention Period | Storage Estimate |
|--------|-----------------|-----------------|
| Prometheus | 15 days | ~500MB for single instance with 15s scrape interval |
| Loki | 30 days | ~1GB depending on log volume |
| Grafana | Indefinite (configuration only) | ~50MB |
