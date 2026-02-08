# Grafana Dashboards Guide

**Pre-configured dashboards** — 5 custom dashboards for system health, LLM metrics, cache performance, and log analysis.

---

## Dashboard Inventory

| Dashboard | Folder | Purpose | Panels | Refresh |
|-----------|--------|---------|--------|---------|
| **System Overview** | Operations | High-level health: CPU, memory, HTTP errors | 8 | 30s |
| **Application Overview** | Operations | HTTP request metrics, latency, throughput | 10 | 15s |
| **Cache Overview** | All | Redis cache hit/miss rates, performance | 6 | 30s |
| **LLM Metrics** | Data Science | Token usage, latency, costs by model/agent | 12 | 1m |
| **Log Overview** | All | Error counts, log volume, recent errors | 7 | 30s |

---

## Dashboard 1: System Overview

**Path**: Operations → System Overview  
**Purpose**: First-stop health check for infrastructure issues

### Panels

#### 1.1 CPU Usage (Gauge)
**Metric**: `process_cpu_usage`  
**Query**:
```promql
process_cpu_usage{job="legal-ai-app"}
```
**Thresholds**:
- 🟢 Green: 0-60%
- 🟡 Yellow: 60-80%
- 🔴 Red: 80-100%

**What to watch**: Sustained >80% indicates resource exhaustion

---

#### 1.2 JVM Memory Usage (Graph)
**Metrics**: `jvm_memory_used_bytes`, `jvm_memory_max_bytes`  
**Query**:
```promql
# Memory usage percentage
(jvm_memory_used_bytes{job="legal-ai-app", area="heap"} 
/ 
jvm_memory_max_bytes{job="legal-ai-app", area="heap"}) * 100
```
**Thresholds**:
- Normal: <70%
- Warning: 70-85%
- Critical: >85%

**What to watch**: Sawtooth pattern is normal (GC cycles). Flat line near 100% = memory leak

---

#### 1.3 Thread Count (Graph)
**Metric**: `jvm_threads_live`  
**Query**:
```promql
jvm_threads_live{job="legal-ai-app"}
```
**Typical values**: 50-150 threads  
**What to watch**: Sudden spike >300 may indicate thread leak

---

#### 1.4 GC Pause Time (Graph)
**Metric**: `jvm_gc_pause_seconds`  
**Query**:
```promql
rate(jvm_gc_pause_seconds_sum{job="legal-ai-app"}[5m])
```
**Normal**: <100ms per 5min  
**What to watch**: Frequent long pauses (>1s) cause request timeouts

---

#### 1.5 HTTP Request Rate (Graph)
**Metric**: `http_server_requests_seconds_count`  
**Query**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m]))
```
**Typical values**: 10-100 req/sec (depends on load)  
**What to watch**: Sudden drop may indicate app crash or upstream issue

---

#### 1.6 HTTP Error Rate (Graph)
**Metric**: `http_server_requests_seconds_count{status=~"4..|5.."}`  
**Query**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"5.."}[5m]))
```
**Thresholds**:
- 🟢 <1 error/min
- 🟡 1-5 errors/min
- 🔴 >5 errors/min

**What to watch**: Spike in 5xx errors = backend failures

---

#### 1.7 Database Connection Pool (Gauge)
**Metric**: `hikaricp_connections_active`  
**Query**:
```promql
hikaricp_connections_active{job="legal-ai-app", pool="HikariPool-1"}
```
**Max connections**: 10 (default HikariCP)  
**What to watch**: Consistently at max = need to increase pool size

---

#### 1.8 Disk Space (Gauge)
**Metric**: `system_disk_free_bytes` (if enabled)  
**Query**:
```promql
system_disk_free_bytes{job="legal-ai-app"} / (1024^3)
```
**Thresholds**:
- 🟢 >10 GB free
- 🟡 5-10 GB free
- 🔴 <5 GB free

---

## Dashboard 2: Application Overview

**Path**: Operations → Application Overview  
**Purpose**: Deep dive into HTTP request performance

### Panels

#### 2.1 Request Latency (p50, p95, p99) (Graph)
**Metric**: `http_server_requests_seconds`  
**Query**:
```promql
# p50
histogram_quantile(0.5, 
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le))

# p95
histogram_quantile(0.95, ...)

# p99
histogram_quantile(0.99, ...)
```
**Expected latencies**:
- p50: <500ms
- p95: <2s
- p99: <5s

**What to watch**: p99 >10s indicates slow queries or LLM timeouts

---

#### 2.2 Requests by Endpoint (Bar Gauge)
**Query**:
```promql
topk(10, 
  sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m])) 
  by (uri))
```
**Top endpoints**: `/api/chat`, `/api/documents/upload`, `/actuator/health`

---

#### 2.3 Errors by Status Code (Pie Chart)
**Query**:
```promql
sum(increase(http_server_requests_seconds_count{job="legal-ai-app", status=~"[45].."}[1h])) 
by (status)
```
**Common errors**:
- 400: Bad request (validation error)
- 401: Unauthorized (missing/invalid token)
- 429: Rate limit exceeded
- 500: Internal server error
- 503: Service unavailable (LLM provider down)

---

#### 2.4 Active Sessions (Stat)
**Metric**: `spring_session_active`  
**Query**:
```promql
spring_session_active{job="legal-ai-app"}
```
**What to watch**: Sudden drop = session store issue

---

#### 2.5 Tomcat Thread Usage (Graph)
**Metrics**: `tomcat_threads_busy`, `tomcat_threads_current`  
**Query**:
```promql
tomcat_threads_busy{job="legal-ai-app"}
```
**Max threads**: 200 (default)  
**What to watch**: Consistently at max = increase `server.tomcat.threads.max`

---

## Dashboard 3: Cache Overview

**Path**: All → Cache Overview  
**Purpose**: Monitor Redis cache effectiveness

### Panels

#### 3.1 Cache Hit Rate (Gauge)
**Query**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="hit"}[5m]))
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
* 100
```
**Thresholds**:
- 🟢 >70% (excellent)
- 🟡 50-70% (good)
- 🔴 <50% (poor)

**What to watch**: Low hit rate = queries too unique or TTL too short

---

#### 3.2 Cache Miss Rate (Gauge)
**Query**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="miss"}[5m]))
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
* 100
```

---

#### 3.3 Cache Operations by Type (Graph)
**Query**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app"}[5m])) by (cache)
```
**Caches**: `chat`, `agent`, `analysis`, `document`, `embedding`, `session`

---

#### 3.4 Cache Size (Stat)
**Metric**: `cache_size`  
**Query**:
```promql
cache_size{job="legal-ai-app"}
```
**What to watch**: Size approaching Redis `maxmemory` limit

---

#### 3.5 Cache Evictions (Graph)
**Metric**: `cache_evictions_total`  
**Query**:
```promql
rate(cache_evictions_total{job="legal-ai-app"}[5m])
```
**What to watch**: High eviction rate = cache too small or TTL too short

---

#### 3.6 Redis Memory Usage (Graph)
**Metric**: `redis_memory_used_bytes` (if Redis exporter enabled)  
**Query**:
```promql
redis_memory_used_bytes / (1024^2)
```
**Max**: 2-4 GB (typical configuration)

---

## Dashboard 4: LLM Metrics

**Path**: Data Science → LLM Metrics  
**Purpose**: Monitor LLM usage, costs, and performance

### Panels

#### 4.1 LLM Calls per Minute (Graph)
**Metric**: `llm_calls_total`  
**Query**:
```promql
sum(rate(llm_calls_total{job="legal-ai-app"}[5m])) * 60
```
**Typical values**: 10-50 calls/min  
**What to watch**: Spike may indicate cache miss storm

---

#### 4.2 LLM Calls by Agent (Pie Chart)
**Query**:
```promql
sum(increase(llm_calls_total{job="legal-ai-app"}[1h])) by (agent_type)
```
**Agent distribution**:
- LEGAL_RESEARCH: 30%
- CONTRACT_ANALYSIS: 40%
- DOCUMENT_DRAFTING: 15%
- GENERAL_LEGAL: 10%
- ORCHESTRATOR: 5%

---

#### 4.3 LLM Calls by Model (Bar Gauge)
**Query**:
```promql
sum(increase(llm_calls_total{job="legal-ai-app"}[1h])) by (model)
```
**Models**: gpt-4, claude-sonnet-4, gemini-pro

---

#### 4.4 Average LLM Latency (Graph)
**Metric**: `llm_call_duration_seconds`  
**Query**:
```promql
histogram_quantile(0.5, 
  sum(rate(llm_call_duration_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le, agent_type))
```
**Expected latencies**:
- GPT-4: 2-4s
- Claude: 3-5s
- Gemini: 2-3s

**What to watch**: Latency >10s = provider throttling or network issue

---

#### 4.5 Token Usage (Input vs Output) (Graph)
**Metric**: `llm_tokens_total`  
**Query**:
```promql
sum(rate(llm_tokens_total{job="legal-ai-app", type="input"}[5m])) * 60
sum(rate(llm_tokens_total{job="legal-ai-app", type="output"}[5m])) * 60
```
**What to watch**: High input tokens = large context (RAG retrieval)

---

#### 4.6 Total Tokens by Model (Stat)
**Query**:
```promql
sum(increase(llm_tokens_total{job="legal-ai-app"}[24h])) by (model)
```
**Daily usage**: 1-5M tokens (typical)

---

#### 4.7 Estimated Cost per Hour (Stat)
**Formula**: `(input_tokens * input_price + output_tokens * output_price) / 1000`

**Pricing** (as of 2026-02-08):
- GPT-4: $0.03/1K input, $0.06/1K output
- Claude Sonnet 4: $0.015/1K input, $0.075/1K output
- Gemini Pro: $0.0005/1K input, $0.0015/1K output

**Query**:
```promql
# GPT-4 cost
(
  sum(rate(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="input"}[1h])) * 3600 * 0.03 / 1000
  +
  sum(rate(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="output"}[1h])) * 3600 * 0.06 / 1000
)
```

---

#### 4.8 Cache Hit Rate (LLM-specific) (Gauge)
**Query**:
```promql
sum(rate(llm_cache_hits_total{job="legal-ai-app"}[5m]))
/
(sum(rate(llm_cache_hits_total{job="legal-ai-app"}[5m])) 
 + sum(rate(llm_cache_misses_total{job="legal-ai-app"}[5m])))
* 100
```
**Target**: >50% (each cache hit saves 2-5s + API cost)

---

#### 4.9 LLM Error Rate (Graph)
**Metric**: `llm_errors_total`  
**Query**:
```promql
sum(rate(llm_errors_total{job="legal-ai-app"}[5m])) by (error_type)
```
**Error types**:
- `rate_limit`: Provider rate limit exceeded
- `timeout`: Request timeout (>30s)
- `invalid_request`: Malformed prompt
- `api_error`: Provider internal error

---

## Dashboard 5: Log Overview

**Path**: All → Log Overview  
**Purpose**: Quick access to recent errors and log volume

### Panels

#### 5.1 Error Count (Last Hour) (Stat)
**LogQL**:
```logql
count_over_time({job="docker", level="ERROR"}[1h])
```
**Thresholds**:
- 🟢 <10 errors
- 🟡 10-50 errors
- 🔴 >50 errors

---

#### 5.2 Log Volume by Level (Graph)
**LogQL**:
```logql
sum(rate({job="docker"}[5m])) by (level)
```
**Levels**: ERROR, WARN, INFO, DEBUG

---

#### 5.3 Recent Errors (Table)
**LogQL**:
```logql
{job="docker", level="ERROR"} 
| json 
| line_format "{{.timestamp}} [{{.logger_name}}] {{.message}}"
```
**Columns**: Timestamp, Logger, Message  
**Limit**: 50 most recent

---

#### 5.4 Top Error Messages (Bar Chart)
**LogQL**:
```logql
topk(10, 
  sum(count_over_time({job="docker", level="ERROR"}[1h])) by (message)
)
```

---

#### 5.5 Logs by Service (Pie Chart)
**LogQL**:
```logql
sum(count_over_time({job="docker"}[1h])) by (container)
```

---

## Investigation Workflows

### Workflow 1: Investigating Slow Responses

**Symptoms**: Users report slow chat responses

**Steps**:
1. **System Overview** → Check CPU/Memory (rule out resource exhaustion)
2. **Application Overview** → Check p95/p99 latency (identify slow endpoints)
3. **LLM Metrics** → Check average LLM latency (LLM provider issue?)
4. **Cache Overview** → Check cache hit rate (low = repeated expensive calls)
5. **Log Overview** → Search for timeouts: `{job="docker"} |= "timeout"`

**Common causes**:
- LLM provider throttling → Check `llm_errors_total{error_type="rate_limit"}`
- Cache miss storm → Check `cache_gets_total{result="miss"}`
- Database slow query → Check `hikaricp_connections_pending`

---

### Workflow 2: Investigating High Error Rate

**Symptoms**: Spike in HTTP 5xx errors

**Steps**:
1. **System Overview** → HTTP Error Rate panel (confirm spike timing)
2. **Application Overview** → Errors by Status Code (identify specific status)
3. **Log Overview** → Recent Errors table (read stack traces)
4. **Grafana Explore** → Drill down by logger:
   ```logql
   {job="docker", level="ERROR", logger_name="com.example.service.ChatService"}
   ```

**Common causes**:
- LLM API down → Check `llm_errors_total{error_type="api_error"}`
- Database connection timeout → Check `hikaricp_connections_timeout`
- Out of memory → Check JVM Memory Usage panel

---

### Workflow 3: Cost Analysis

**Goal**: Analyze LLM token usage and cost per agent

**Steps**:
1. **LLM Metrics** → Total Tokens by Model (daily usage)
2. **LLM Metrics** → Estimated Cost per Hour (extrapolate daily/monthly)
3. **LLM Metrics** → LLM Calls by Agent (identify expensive agents)
4. **Cache Overview** → Cache Hit Rate (optimize to reduce costs)

**Optimization ideas**:
- Increase cache TTL for expensive queries
- Switch high-volume agents to cheaper models (Gemini Pro)
- Implement prompt compression (reduce input tokens)

---

## Grafana Tips

### Time Range Selection

**Presets**:
- Last 5 minutes: Real-time monitoring
- Last 1 hour: Recent investigation
- Last 24 hours: Daily patterns
- Last 7 days: Weekly trends

**Custom**: Use for incident investigation (e.g., "2026-02-08 14:00 to 14:30")

---

### Variables (Templating)

**Dashboard variables** (if configured):
- `$agent_type`: Filter by agent (LEGAL_RESEARCH, CONTRACT_ANALYSIS, etc.)
- `$model`: Filter by LLM model (gpt-4, claude-sonnet-4, gemini-pro)
- `$interval`: Auto-adjust time granularity (1m, 5m, 1h)

**Usage in queries**:
```promql
llm_calls_total{agent_type="$agent_type", model="$model"}
```

---

### Annotations

**Add annotations** for deployments, incidents, config changes:
1. Dashboard Settings → Annotations → Add Annotation Query
2. **Query** (example for deployments):
   ```logql
   {job="docker"} |= "Application started"
   ```

**Benefit**: Correlate metrics with events (e.g., error spike after deployment)

---

## Related Documentation

- [Monitoring Overview](./overview.md) — Architecture and access information
- [Prometheus Queries Reference](./prometheus-queries.md) — PromQL examples
- [Loki Log Queries Guide](./loki-log-queries.md) — LogQL examples
- [Custom Metrics Reference](./custom-metrics.md) — Application metrics definitions
