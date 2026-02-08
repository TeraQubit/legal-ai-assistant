# Monitoring Stack Overview

**Observability platform** — Prometheus metrics + Grafana dashboards + Loki log aggregation for comprehensive system monitoring.

---

## Architecture Diagram

```mermaid
flowchart TD
    App[Legal AI App<br/>:8080] -->|Scrape /actuator/prometheus<br/>every 15s| Prometheus[Prometheus<br/>:9090]
    
    App -->|JSON logs<br/>stdout| Docker[Docker<br/>Container Logs]
    Docker -->|Tail logs| Promtail[Promtail<br/>agent]
    Promtail -->|Parse & forward| Loki[Loki<br/>:3100]
    
    Prometheus --> Grafana[Grafana<br/>:3000]
    Loki --> Grafana
    
    User([Developer]) -->|View dashboards| Grafana
    User -->|Query metrics| Prometheus
    User -->|Search logs| Grafana
    
    style App fill:#50c878,color:#fff
    style Prometheus fill:#e74c3c,color:#fff
    style Loki fill:#f39c12,color:#fff
    style Grafana fill:#e67e22,color:#fff
```

---

## Component Inventory

| Component | Technology | Version | Port | Purpose | Data Retention |
|-----------|------------|---------|------|---------|----------------|
| **Legal AI App** | Spring Boot + Micrometer | 3.5.9 | 8080 | Application metrics + JSON logs | N/A (exported) |
| **Prometheus** | Prometheus Server | v2.52.0 | 9090 | Metrics collection & storage | 15 days |
| **Grafana** | Grafana | 10.4.3 | 3000 | Visualization dashboards | N/A (queries Prometheus/Loki) |
| **Loki** | Grafana Loki | 2.9.7 | 3100 | Log aggregation & indexing | 30 days |
| **Promtail** | Promtail Agent | 2.9.7 | 9080 | Log shipping from Docker | N/A (streams to Loki) |

---

## Data Flow Overview

### 1. Metrics Collection Flow

```
Application → Micrometer Registry → /actuator/prometheus endpoint
    ↓
Prometheus scrapes endpoint (15-second interval)
    ↓
Prometheus TSDB storage (time-series database)
    ↓
Grafana queries Prometheus (PromQL)
    ↓
Dashboard visualization
```

**Metric Types**:
- **Counters**: `llm_calls_total`, `cache_gets_total`, `http_server_requests_seconds_count`
- **Gauges**: `jvm_memory_used_bytes`, `cache_size`, `process_cpu_usage`
- **Timers/Histograms**: `llm_call_duration_seconds`, `http_server_requests_seconds`

---

### 2. Log Collection Flow

```
Application → Logback JSON encoder → stdout
    ↓
Docker captures container logs
    ↓
Promtail tails /var/lib/docker/containers/*/*.log
    ↓
Promtail parses JSON + adds labels (job, level, logger_name)
    ↓
Promtail forwards to Loki (HTTP push)
    ↓
Loki indexes logs by labels (not full-text)
    ↓
Grafana queries Loki (LogQL)
    ↓
Log exploration + alerting
```

**Log Levels**: `ERROR`, `WARN`, `INFO`, `DEBUG`, `TRACE`

**Key Labels**:
- `job`: Docker service name (e.g., `legal-ai-app`)
- `level`: Log level (ERROR, WARN, INFO)
- `logger_name`: Java class name (e.g., `com.example.service.ChatService`)
- `container`: Docker container ID

---

## Access Information

### Default URLs (Local Development)

| Service | URL | Credentials | Purpose |
|---------|-----|-------------|---------|
| **Grafana** | http://localhost:3000 | admin / admin | Dashboards + log exploration |
| **Prometheus** | http://localhost:9090 | None | Metrics query UI |
| **Loki** | http://localhost:3100 | None | API only (no UI, use Grafana) |
| **Application** | http://localhost:8080 | None | API + metrics endpoint |

### Prometheus Web UI Features

- **Targets**: View scrape status of all endpoints → http://localhost:9090/targets
- **Graph**: Execute PromQL queries + visualize → http://localhost:9090/graph
- **Alerts**: View active/pending alerts → http://localhost:9090/alerts
- **Config**: View Prometheus configuration → http://localhost:9090/config

### Grafana First Login

1. Navigate to http://localhost:3000
2. Login: **admin** / **admin**
3. Prompted to change password (skip for development)
4. Pre-configured datasources:
   - **Prometheus** (default, already connected)
   - **Loki** (default, already connected)
5. Pre-provisioned dashboards:
   - 5 custom dashboards in **Operations**, **Data Science**, **All** folders

---

## Metrics Endpoint

### /actuator/prometheus

**URL**: http://localhost:8080/actuator/prometheus

**Format**: Prometheus exposition format (plain text)

**Example Output**:
```
# HELP llm_calls_total Total number of LLM calls
# TYPE llm_calls_total counter
llm_calls_total{agent_type="LEGAL_RESEARCH",cached="false",model="gpt-4"} 145.0
llm_calls_total{agent_type="CONTRACT_ANALYSIS",cached="false",model="claude-sonnet-4"} 82.0

# HELP llm_call_duration_seconds LLM call duration
# TYPE llm_call_duration_seconds summary
llm_call_duration_seconds_count{agent_type="LEGAL_RESEARCH",model="gpt-4"} 145.0
llm_call_duration_seconds_sum{agent_type="LEGAL_RESEARCH",model="gpt-4"} 487.3
llm_call_duration_seconds{agent_type="LEGAL_RESEARCH",model="gpt-4",quantile="0.5"} 3.2
llm_call_duration_seconds{agent_type="LEGAL_RESEARCH",model="gpt-4",quantile="0.95"} 5.8

# HELP cache_gets_total Cache get operations
# TYPE cache_gets_total counter
cache_gets_total{cache="chat",result="hit"} 432.0
cache_gets_total{cache="chat",result="miss"} 123.0
```

**Common Metrics**:
- **JVM**: `jvm_memory_used_bytes`, `jvm_threads_live`, `process_cpu_usage`
- **HTTP**: `http_server_requests_seconds_*`, `tomcat_threads_busy`
- **Cache**: `cache_gets_total`, `cache_size`
- **Custom**: `llm_calls_total`, `llm_call_duration_seconds`, `llm_tokens_total`

---

## Scrape Configuration

### prometheus.yml

```yaml
global:
  scrape_interval: 15s       # Default scrape frequency
  evaluation_interval: 15s   # Rule evaluation frequency
  external_labels:
    cluster: 'docker-local'
    env: 'development'

scrape_configs:
  - job_name: 'legal-ai-app'
    static_configs:
      - targets: ['legal-ai-app:8080']  # Docker service name
    metrics_path: '/actuator/prometheus'
    scrape_interval: 15s
    scrape_timeout: 10s
```

**Key Settings**:
- `scrape_interval: 15s`: Prometheus pulls metrics every 15 seconds
- `scrape_timeout: 10s`: Request timeout (must be < scrape_interval)
- `targets`: Docker service name (DNS resolution via Docker network)

---

## Promtail Configuration

### promtail-config.yml

```yaml
server:
  http_listen_port: 9080

positions:
  filename: /tmp/positions.yaml  # Track which logs have been read

clients:
  - url: http://loki:3100/loki/api/v1/push

scrape_configs:
  - job_name: docker
    docker_sd_configs:
      - host: unix:///var/run/docker.sock
        refresh_interval: 5s
    
    relabel_configs:
      # Extract container name
      - source_labels: ['__meta_docker_container_name']
        regex: '/(.*)'
        target_label: 'container'
      
      # Only scrape legal-ai-app container
      - source_labels: ['container']
        regex: 'legal-ai-app'
        action: keep
    
    pipeline_stages:
      # Parse JSON logs
      - json:
          expressions:
            level: level
            timestamp: timestamp
            logger: logger_name
            message: message
      
      # Set log level as label
      - labels:
          level:
          logger:
      
      # Parse timestamp
      - timestamp:
          source: timestamp
          format: RFC3339
```

**Key Features**:
- **Auto-discovery**: Finds containers via Docker socket
- **JSON parsing**: Extracts structured log fields
- **Label extraction**: Adds `level`, `logger`, `container` labels
- **Filtering**: Only ships logs from `legal-ai-app` container

---

## Data Retention Policies

### Prometheus Retention

```yaml
# prometheus.yml
storage:
  tsdb:
    retention.time: 15d        # Keep metrics for 15 days
    retention.size: 10GB       # Max storage size
```

**Disk Usage**: ~500 MB per day (15-second scrape interval)

### Loki Retention

```yaml
# loki-config.yml
limits_config:
  retention_period: 720h       # 30 days

table_manager:
  retention_deletes_enabled: true
  retention_period: 720h
```

**Disk Usage**: ~100-200 MB per day (depends on log volume)

### Cleanup Commands

**Prometheus** (manual cleanup):
```bash
# Delete old data
docker exec -it legal-ai-prometheus \
  rm -rf /prometheus/data/chunks_head/*

# Restart Prometheus to rebuild
docker restart legal-ai-prometheus
```

**Loki** (automatic cleanup via retention policy)
```bash
# Check current storage
docker exec -it legal-ai-loki du -sh /loki/chunks

# Trigger compaction (manual)
curl -X POST http://localhost:3100/loki/api/v1/flush
```

---

## Health Checks

### Verify Prometheus Scraping

```bash
# Check Prometheus targets
curl -s http://localhost:9090/api/v1/targets | jq '.data.activeTargets[] | {job, health, lastScrape}'

# Expected output:
{
  "job": "legal-ai-app",
  "health": "up",
  "lastScrape": "2026-02-08T10:30:45Z"
}
```

### Verify Loki Log Ingestion

```bash
# Check Loki ready status
curl -s http://localhost:3100/ready

# Query recent logs
curl -G -s http://localhost:3100/loki/api/v1/query \
  --data-urlencode 'query={job="docker"}' \
  --data-urlencode 'limit=10' | jq '.data.result'
```

### Verify Promtail Status

```bash
# Check Promtail metrics
curl -s http://localhost:9080/metrics | grep promtail_

# Key metric: promtail_sent_entries_total (should increase)
promtail_sent_entries_total{host="legal-ai-promtail"} 15432
```

---

## Monitoring Best Practices

### 1. Dashboard Organization

**Folder Structure**:
- **Operations**: System health (CPU, memory, HTTP errors)
- **Data Science**: LLM metrics (tokens, latency, costs)
- **All**: Shared dashboards (cache, logs, database)

**Dashboard Naming**:
- `[Ops] System Overview` — High-level health check
- `[DS] LLM Metrics` — Token usage, model performance
- `[All] Cache Overview` — Hit rates, miss reasons

### 2. Alert Configuration

**Key Alerts** (to implement):
- High error rate: `rate(http_server_requests_seconds_count{status=~"5.."}[5m]) > 0.05`
- Memory pressure: `jvm_memory_used_bytes / jvm_memory_max_bytes > 0.9`
- Cache miss spike: `rate(cache_gets_total{result="miss"}[5m]) > 10`
- LLM latency: `histogram_quantile(0.95, llm_call_duration_seconds) > 10`

### 3. Query Optimization

**Efficient PromQL**:
```promql
# ❌ SLOW: Aggregates all time series first
sum(rate(http_server_requests_seconds_count[5m]))

# ✅ FAST: Filters first, then aggregates
sum(rate(http_server_requests_seconds_count{status="200"}[5m]))
```

**Efficient LogQL**:
```logql
# ❌ SLOW: Full-text search (no label filter)
{} |= "ERROR"

# ✅ FAST: Label filter first
{job="docker", level="ERROR"}
```

---

## Troubleshooting

### Issue: Prometheus not scraping targets

**Symptoms**: `health: down` in http://localhost:9090/targets

**Diagnosis**:
```bash
# Check Prometheus logs
docker logs legal-ai-prometheus

# Check target reachability from Prometheus container
docker exec -it legal-ai-prometheus \
  wget -qO- http://legal-ai-app:8080/actuator/prometheus
```

**Solutions**:
1. Verify Docker network: `docker network inspect legal-ai-assistant_default`
2. Check app health: `curl http://localhost:8080/actuator/health`
3. Restart Prometheus: `docker restart legal-ai-prometheus`

---

### Issue: Grafana dashboards show "No data"

**Symptoms**: Empty panels in dashboards

**Diagnosis**:
```bash
# Check datasource connection in Grafana
# Go to Configuration → Data Sources → Prometheus → Test

# Verify metrics exist
curl -s http://localhost:9090/api/v1/query?query=up | jq
```

**Solutions**:
1. Wait 1-2 minutes for first scrape
2. Check time range selector (must overlap with data)
3. Verify query syntax in Grafana Explore

---

### Issue: Loki logs not appearing

**Symptoms**: Empty log results in Grafana Explore

**Diagnosis**:
```bash
# Check Promtail logs
docker logs legal-ai-promtail

# Check Loki API directly
curl -G http://localhost:3100/loki/api/v1/label/job/values
```

**Solutions**:
1. Verify Promtail is running: `docker ps | grep promtail`
2. Check Promtail positions file: `docker exec -it legal-ai-promtail cat /tmp/positions.yaml`
3. Ensure app is logging: `docker logs legal-ai-app | head -n 20`
4. Restart Promtail: `docker restart legal-ai-promtail`

---

## Related Documentation

- [Grafana Dashboards Guide](./grafana-dashboards.md) — Dashboard inventory + panel descriptions
- [Prometheus Queries Reference](./prometheus-queries.md) — PromQL examples by category
- [Loki Log Queries Guide](./loki-log-queries.md) — LogQL syntax + query examples
- [Custom Metrics Reference](./custom-metrics.md) — Application-specific metrics
- [System Overview](../architecture/overview.md) — Monitoring in overall architecture
