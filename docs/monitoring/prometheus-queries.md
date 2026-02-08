# Prometheus Queries Reference

**PromQL examples** — Production-ready queries for monitoring JVM health, HTTP performance, cache metrics, and LLM usage.

---

## Query Structure Basics

### Metric Types

| Type | Example | Description |
|------|---------|-------------|
| **Counter** | `llm_calls_total` | Monotonically increasing (resets on restart) |
| **Gauge** | `jvm_memory_used_bytes` | Can increase or decrease |
| **Histogram** | `http_server_requests_seconds_bucket` | Distribution of values (latency, size) |
| **Summary** | `llm_call_duration_seconds` | Quantiles calculated by app |

### Common Functions

| Function | Purpose | Example |
|----------|---------|---------|
| `rate()` | Per-second rate over time window | `rate(http_requests_total[5m])` |
| `irate()` | Instant rate (last 2 samples) | `irate(cpu_usage[1m])` |
| `increase()` | Total increase over time window | `increase(errors_total[1h])` |
| `histogram_quantile()` | Calculate percentiles | `histogram_quantile(0.95, rate(latency_bucket[5m]))` |
| `sum()` | Aggregate across labels | `sum(rate(requests[5m])) by (endpoint)` |
| `topk()` | Top K values | `topk(10, request_count)` |

---

## JVM Health Queries

### CPU Usage

**Current CPU usage percentage**:
```promql
process_cpu_usage{job="legal-ai-app"} * 100
```
**Expected**: 10-40% (idle), 40-80% (active load)

---

**Average CPU usage (5-minute window)**:
```promql
avg_over_time(process_cpu_usage{job="legal-ai-app"}[5m]) * 100
```

---

### Memory

**Heap memory usage percentage**:
```promql
(jvm_memory_used_bytes{job="legal-ai-app", area="heap"} 
/ 
jvm_memory_max_bytes{job="legal-ai-app", area="heap"}) * 100
```
**Expected**: 30-70% (normal), >85% (memory pressure)

---

**Non-heap memory (Metaspace, Code Cache)**:
```promql
jvm_memory_used_bytes{job="legal-ai-app", area="nonheap"}
```

---

**Memory by pool (Eden, Old Gen, Survivor)**:
```promql
jvm_memory_used_bytes{job="legal-ai-app"} and on(id) 
jvm_memory_max_bytes{job="legal-ai-app"} > 0
```

---

### Garbage Collection

**GC pause time rate (seconds per minute)**:
```promql
rate(jvm_gc_pause_seconds_sum{job="legal-ai-app"}[5m]) * 60
```
**Expected**: <1 second per minute  
**Alert**: >5 seconds per minute (GC thrashing)

---

**GC count rate (collections per minute)**:
```promql
rate(jvm_gc_pause_seconds_count{job="legal-ai-app"}[5m]) * 60
```

---

**Average GC pause duration**:
```promql
rate(jvm_gc_pause_seconds_sum{job="legal-ai-app"}[5m])
/
rate(jvm_gc_pause_seconds_count{job="legal-ai-app"}[5m])
```

---

### Threads

**Active thread count**:
```promql
jvm_threads_live{job="legal-ai-app"}
```
**Expected**: 50-150 threads

---

**Thread states breakdown**:
```promql
jvm_threads_states_threads{job="legal-ai-app"}
```
**States**: runnable, blocked, waiting, timed-waiting

---

## HTTP Performance Queries

### Request Rate

**Total requests per second**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m]))
```

---

**Requests per second by endpoint**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m])) 
by (uri)
```

---

**Top 10 busiest endpoints**:
```promql
topk(10, 
  sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m])) 
  by (uri)
)
```

---

### Response Latency

**p50 (median) latency across all endpoints**:
```promql
histogram_quantile(0.5, 
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
)
```

---

**p95 latency across all endpoints**:
```promql
histogram_quantile(0.95, 
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
)
```

---

**p99 latency across all endpoints**:
```promql
histogram_quantile(0.99, 
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
)
```

---

**Latency by endpoint (p95)**:
```promql
histogram_quantile(0.95, 
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le, uri)
)
```

---

**Average latency (simple)**:
```promql
rate(http_server_requests_seconds_sum{job="legal-ai-app"}[5m])
/
rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m])
```

---

### Error Rate

**HTTP 5xx error rate (errors per second)**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"5.."}[5m]))
```

---

**HTTP 4xx error rate**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"4.."}[5m]))
```

---

**Error percentage (5xx)**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"5.."}[5m]))
/
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m]))
* 100
```

---

**Errors by status code**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"[45].."}[5m])) 
by (status)
```

---

**Top 5 endpoints with most errors**:
```promql
topk(5, 
  sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"5.."}[5m])) 
  by (uri)
)
```

---

### Throughput

**Total requests in last hour**:
```promql
increase(http_server_requests_seconds_count{job="legal-ai-app"}[1h])
```

---

**Requests per minute (by method)**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m])) 
by (method) * 60
```

---

## Cache Performance Queries

### Hit Rate

**Cache hit rate (percentage)**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="hit"}[5m]))
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
* 100
```
**Target**: >70%

---

**Hit rate by cache namespace**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="hit"}[5m])) by (cache)
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m])) by (cache)
* 100
```

---

### Miss Rate

**Cache miss rate (percentage)**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="miss"}[5m]))
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
* 100
```

---

**Total misses in last hour**:
```promql
increase(cache_gets_total{job="legal-ai-app", result="miss"}[1h])
```

---

### Operations

**Cache gets per second**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
```

---

**Cache puts per second**:
```promql
sum(rate(cache_puts_total{job="legal-ai-app"}[5m]))
```

---

**Cache operations by type**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app"}[5m])) by (cache)
```

---

### Size & Evictions

**Current cache size (entries)**:
```promql
cache_size{job="legal-ai-app"}
```

---

**Cache eviction rate**:
```promql
rate(cache_evictions_total{job="legal-ai-app"}[5m])
```
**Expected**: Low (<1/sec), high eviction = cache too small

---

**Total evictions in last 24 hours**:
```promql
increase(cache_evictions_total{job="legal-ai-app"}[24h])
```

---

## LLM Metrics Queries

### Call Volume

**LLM calls per minute**:
```promql
sum(rate(llm_calls_total{job="legal-ai-app"}[5m])) * 60
```

---

**Calls by agent type**:
```promql
sum(rate(llm_calls_total{job="legal-ai-app"}[5m])) by (agent_type) * 60
```

---

**Calls by model**:
```promql
sum(rate(llm_calls_total{job="legal-ai-app"}[5m])) by (model) * 60
```

---

**Total calls today**:
```promql
increase(llm_calls_total{job="legal-ai-app"}[24h])
```

---

### Latency

**Average LLM call duration**:
```promql
rate(llm_call_duration_seconds_sum{job="legal-ai-app"}[5m])
/
rate(llm_call_duration_seconds_count{job="legal-ai-app"}[5m])
```

---

**p95 LLM latency**:
```promql
histogram_quantile(0.95, 
  sum(rate(llm_call_duration_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
)
```

---

**Latency by agent**:
```promql
histogram_quantile(0.95, 
  sum(rate(llm_call_duration_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le, agent_type)
)
```

---

**Slowest agent (p99)**:
```promql
topk(1, 
  histogram_quantile(0.99, 
    sum(rate(llm_call_duration_seconds_bucket{job="legal-ai-app"}[5m])) 
    by (le, agent_type)
  )
)
```

---

### Token Usage

**Input tokens per minute**:
```promql
sum(rate(llm_tokens_total{job="legal-ai-app", type="input"}[5m])) * 60
```

---

**Output tokens per minute**:
```promql
sum(rate(llm_tokens_total{job="legal-ai-app", type="output"}[5m])) * 60
```

---

**Total tokens by model (last 24h)**:
```promql
sum(increase(llm_tokens_total{job="legal-ai-app"}[24h])) by (model)
```

---

**Tokens by agent type**:
```promql
sum(rate(llm_tokens_total{job="legal-ai-app"}[5m])) by (agent_type) * 60
```

---

### Cost Estimation

**Estimated cost per hour (GPT-4)**:
```promql
(
  sum(rate(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="input"}[1h])) * 3600 * 0.03 / 1000
  +
  sum(rate(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="output"}[1h])) * 3600 * 0.06 / 1000
)
```

---

**Estimated cost per hour (Claude Sonnet 4)**:
```promql
(
  sum(rate(llm_tokens_total{job="legal-ai-app", model="claude-sonnet-4", type="input"}[1h])) * 3600 * 0.015 / 1000
  +
  sum(rate(llm_tokens_total{job="legal-ai-app", model="claude-sonnet-4", type="output"}[1h])) * 3600 * 0.075 / 1000
)
```

---

**Total estimated daily cost (all models)**:
```promql
(
  sum(increase(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="input"}[24h])) * 0.03 / 1000
  + sum(increase(llm_tokens_total{job="legal-ai-app", model="gpt-4", type="output"}[24h])) * 0.06 / 1000
  + sum(increase(llm_tokens_total{job="legal-ai-app", model="claude-sonnet-4", type="input"}[24h])) * 0.015 / 1000
  + sum(increase(llm_tokens_total{job="legal-ai-app", model="claude-sonnet-4", type="output"}[24h])) * 0.075 / 1000
  + sum(increase(llm_tokens_total{job="legal-ai-app", model="gemini-pro", type="input"}[24h])) * 0.0005 / 1000
  + sum(increase(llm_tokens_total{job="legal-ai-app", model="gemini-pro", type="output"}[24h])) * 0.0015 / 1000
)
```

---

### Error Rate

**LLM error rate (errors per minute)**:
```promql
sum(rate(llm_errors_total{job="legal-ai-app"}[5m])) * 60
```

---

**Errors by type**:
```promql
sum(rate(llm_errors_total{job="legal-ai-app"}[5m])) by (error_type) * 60
```
**Types**: `rate_limit`, `timeout`, `invalid_request`, `api_error`

---

**Error percentage**:
```promql
sum(rate(llm_errors_total{job="legal-ai-app"}[5m]))
/
sum(rate(llm_calls_total{job="legal-ai-app"}[5m]))
* 100
```

---

### Cache Effectiveness

**LLM cache hit rate**:
```promql
sum(rate(llm_cache_hits_total{job="legal-ai-app"}[5m]))
/
(sum(rate(llm_cache_hits_total{job="legal-ai-app"}[5m])) 
 + sum(rate(llm_cache_misses_total{job="legal-ai-app"}[5m])))
* 100
```

---

**Cost savings from cache (per hour)**:
```promql
# Assume average GPT-4 call costs $0.01
sum(rate(llm_cache_hits_total{job="legal-ai-app"}[1h])) * 3600 * 0.01
```

---

## Database Queries

### Connection Pool

**Active connections**:
```promql
hikaricp_connections_active{job="legal-ai-app", pool="HikariPool-1"}
```

---

**Idle connections**:
```promql
hikaricp_connections_idle{job="legal-ai-app", pool="HikariPool-1"}
```

---

**Connection timeout rate**:
```promql
rate(hikaricp_connections_timeout_total{job="legal-ai-app"}[5m])
```

---

**Connection acquisition time (p95)**:
```promql
histogram_quantile(0.95, 
  sum(rate(hikaricp_connections_acquire_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
)
```

---

## Alerting Rules

### Critical Alerts

**High error rate**:
```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app", status=~"5.."}[5m])) > 0.1
```
**Threshold**: >0.1 errors/sec (6 errors/min)

---

**Memory pressure**:
```promql
(jvm_memory_used_bytes{job="legal-ai-app", area="heap"} 
/ 
jvm_memory_max_bytes{job="legal-ai-app", area="heap"}) > 0.9
```
**Threshold**: >90% heap usage

---

**High LLM latency**:
```promql
histogram_quantile(0.95, 
  sum(rate(llm_call_duration_seconds_bucket{job="legal-ai-app"}[5m])) 
  by (le)
) > 10
```
**Threshold**: p95 latency >10 seconds

---

**Low cache hit rate**:
```promql
sum(rate(cache_gets_total{job="legal-ai-app", result="hit"}[5m]))
/
sum(rate(cache_gets_total{job="legal-ai-app"}[5m]))
< 0.3
```
**Threshold**: <30% hit rate

---

### Warning Alerts

**Elevated CPU usage**:
```promql
process_cpu_usage{job="legal-ai-app"} > 0.8
```
**Threshold**: >80% CPU

---

**Thread pool exhaustion**:
```promql
tomcat_threads_busy{job="legal-ai-app"} 
/ 
tomcat_threads_current{job="legal-ai-app"} 
> 0.9
```
**Threshold**: >90% threads busy

---

**High GC time**:
```promql
rate(jvm_gc_pause_seconds_sum{job="legal-ai-app"}[5m]) * 60 > 5
```
**Threshold**: >5 seconds GC per minute

---

## Advanced Queries

### Request Rate Change (Week-over-Week)

```promql
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m]))
/
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m] offset 7d))
```
**Result**: 1.2 = 20% increase vs last week

---

### Predict Memory Exhaustion

```promql
predict_linear(jvm_memory_used_bytes{job="legal-ai-app", area="heap"}[1h], 3600)
```
**Result**: Predicted memory usage in 1 hour (linear extrapolation)

---

### Apdex Score (Application Performance Index)

```promql
(
  sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app", le="0.5"}[5m]))
  + (sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app", le="2"}[5m])) 
     - sum(rate(http_server_requests_seconds_bucket{job="legal-ai-app", le="0.5"}[5m]))) / 2
)
/
sum(rate(http_server_requests_seconds_count{job="legal-ai-app"}[5m]))
```
**Interpretation**: 0-1 score (1 = perfect, <0.5 = poor)

---

## Related Documentation

- [Monitoring Overview](./overview.md) — Prometheus architecture and configuration
- [Grafana Dashboards Guide](./grafana-dashboards.md) — Pre-built dashboard panels
- [Custom Metrics Reference](./custom-metrics.md) — Application-specific metrics
- [Loki Log Queries Guide](./loki-log-queries.md) — LogQL for log analysis
