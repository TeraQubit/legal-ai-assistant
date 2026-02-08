# Custom Metrics Reference

**Application-specific metrics** — Micrometer-based custom metrics for LLM calls, cache performance, and business logic.

---

## Metrics Categories

| Category | Metrics | Purpose |
|----------|---------|---------|
| **LLM Metrics** | 6 metrics | Monitor AI provider calls, latency, tokens, errors |
| **Cache Metrics** | 4 metrics | Track Redis cache effectiveness |
| **Query Metrics** | 3 metrics | Monitor query routing and processing |
| **Document Metrics** | 2 metrics | Track document uploads and processing |

---

## LLM Metrics

### Metric: llm_calls_total

**Type**: Counter  
**Description**: Total number of LLM API calls  
**Labels**:
- `agent_type`: LEGAL_RESEARCH, CONTRACT_ANALYSIS, DOCUMENT_DRAFTING, GENERAL_LEGAL, ORCHESTRATOR
- `model`: gpt-4, claude-sonnet-4, gemini-pro
- `cached`: true/false (whether result was cached)

**Source**: `LlmMetricsService.java`

**Example values**:
```
llm_calls_total{agent_type="LEGAL_RESEARCH", model="gpt-4", cached="false"} 145
llm_calls_total{agent_type="CONTRACT_ANALYSIS", model="claude-sonnet-4", cached="false"} 82
llm_calls_total{agent_type="GENERAL_LEGAL", model="gpt-4", cached="true"} 203
```

**PromQL examples**:
```promql
# Total calls per minute
sum(rate(llm_calls_total[5m])) * 60

# Calls by agent
sum(rate(llm_calls_total[5m])) by (agent_type) * 60

# Cached vs uncached
sum(rate(llm_calls_total[5m])) by (cached) * 60
```

---

### Metric: llm_call_duration_seconds

**Type**: Timer (Summary)  
**Description**: LLM API call duration in seconds  
**Labels**:
- `agent_type`: Agent identifier
- `model`: LLM model name

**Quantiles**: 0.5 (p50), 0.75 (p75), 0.95 (p95), 0.99 (p99)

**Source**: `LlmMetricsService.java`

**Example values**:
```
llm_call_duration_seconds_count{agent_type="LEGAL_RESEARCH", model="gpt-4"} 145
llm_call_duration_seconds_sum{agent_type="LEGAL_RESEARCH", model="gpt-4"} 487.3
llm_call_duration_seconds{agent_type="LEGAL_RESEARCH", model="gpt-4", quantile="0.5"} 3.2
llm_call_duration_seconds{agent_type="LEGAL_RESEARCH", model="gpt-4", quantile="0.95"} 5.8
```

**PromQL examples**:
```promql
# Average duration
rate(llm_call_duration_seconds_sum[5m]) / rate(llm_call_duration_seconds_count[5m])

# p95 latency
histogram_quantile(0.95, sum(rate(llm_call_duration_seconds_bucket[5m])) by (le))

# Slowest agent
topk(1, avg(rate(llm_call_duration_seconds_sum[5m])) by (agent_type))
```

---

### Metric: llm_tokens_total

**Type**: Counter  
**Description**: Total tokens processed (input + output)  
**Labels**:
- `agent_type`: Agent identifier
- `model`: LLM model name
- `type`: input / output

**Source**: `LlmMetricsService.java`

**Example values**:
```
llm_tokens_total{agent_type="LEGAL_RESEARCH", model="gpt-4", type="input"} 125430
llm_tokens_total{agent_type="LEGAL_RESEARCH", model="gpt-4", type="output"} 43210
```

**PromQL examples**:
```promql
# Tokens per minute
sum(rate(llm_tokens_total[5m])) * 60

# Input vs output ratio
sum(rate(llm_tokens_total{type="output"}[5m])) / sum(rate(llm_tokens_total{type="input"}[5m]))

# Tokens by model
sum(rate(llm_tokens_total[5m])) by (model) * 60
```

---

### Metric: llm_errors_total

**Type**: Counter  
**Description**: Total LLM API errors  
**Labels**:
- `agent_type`: Agent identifier
- `model`: LLM model name
- `error_type`: rate_limit, timeout, invalid_request, api_error, connection_error

**Source**: `LlmMetricsService.java`

**Example values**:
```
llm_errors_total{agent_type="LEGAL_RESEARCH", model="gpt-4", error_type="rate_limit"} 12
llm_errors_total{agent_type="CONTRACT_ANALYSIS", model="claude-sonnet-4", error_type="timeout"} 3
```

**PromQL examples**:
```promql
# Error rate
sum(rate(llm_errors_total[5m])) * 60

# Errors by type
sum(rate(llm_errors_total[5m])) by (error_type) * 60

# Error percentage
sum(rate(llm_errors_total[5m])) / sum(rate(llm_calls_total[5m])) * 100
```

---

### Metric: llm_cache_hits_total

**Type**: Counter  
**Description**: LLM cache hits (response served from cache)  
**Labels**:
- `agent_type`: Agent identifier

**Source**: `CachedAgentService.java`

**Example values**:
```
llm_cache_hits_total{agent_type="LEGAL_RESEARCH"} 432
llm_cache_hits_total{agent_type="CONTRACT_ANALYSIS"} 278
```

**PromQL examples**:
```promql
# Cache hit rate
sum(rate(llm_cache_hits_total[5m])) / (sum(rate(llm_cache_hits_total[5m])) + sum(rate(llm_cache_misses_total[5m]))) * 100

# Hits per minute by agent
sum(rate(llm_cache_hits_total[5m])) by (agent_type) * 60
```

---

### Metric: llm_cache_misses_total

**Type**: Counter  
**Description**: LLM cache misses (required fresh API call)  
**Labels**:
- `agent_type`: Agent identifier

**Source**: `CachedAgentService.java`

**Example values**:
```
llm_cache_misses_total{agent_type="LEGAL_RESEARCH"} 123
llm_cache_misses_total{agent_type="CONTRACT_ANALYSIS"} 89
```

---

## Cache Metrics

### Metric: cache_gets_total

**Type**: Counter  
**Description**: Total cache get operations  
**Labels**:
- `cache`: chat, agent, analysis, document, embedding, session
- `result`: hit / miss

**Source**: Spring Cache Metrics (auto-registered)

**Example values**:
```
cache_gets_total{cache="chat", result="hit"} 432
cache_gets_total{cache="chat", result="miss"} 123
cache_gets_total{cache="agent", result="hit"} 278
cache_gets_total{cache="agent", result="miss"} 89
```

**PromQL examples**:
```promql
# Hit rate by cache
sum(rate(cache_gets_total{result="hit"}[5m])) by (cache) / sum(rate(cache_gets_total[5m])) by (cache) * 100

# Total cache operations
sum(rate(cache_gets_total[5m])) * 60
```

---

### Metric: cache_puts_total

**Type**: Counter  
**Description**: Total cache put (write) operations  
**Labels**:
- `cache`: Cache namespace

**Source**: Spring Cache Metrics

**Example values**:
```
cache_puts_total{cache="chat"} 156
cache_puts_total{cache="agent"} 93
```

---

### Metric: cache_evictions_total

**Type**: Counter  
**Description**: Total cache evictions (entries removed)  
**Labels**:
- `cache`: Cache namespace

**Source**: Spring Cache Metrics

**Example values**:
```
cache_evictions_total{cache="chat"} 23
cache_evictions_total{cache="agent"} 12
```

**PromQL examples**:
```promql
# Eviction rate
sum(rate(cache_evictions_total[5m])) by (cache)

# High eviction alert
sum(rate(cache_evictions_total{cache="chat"}[5m])) > 1
```

---

### Metric: cache_size

**Type**: Gauge  
**Description**: Current number of entries in cache  
**Labels**:
- `cache`: Cache namespace

**Source**: `CacheMetricsServiceImpl.java`

**Example values**:
```
cache_size{cache="chat"} 1523
cache_size{cache="agent"} 847
cache_size{cache="embedding"} 4231
```

**PromQL examples**:
```promql
# Current cache sizes
cache_size

# Cache size trend
avg_over_time(cache_size{cache="chat"}[1h])
```

---

## Query Metrics

### Metric: query_routing_duration_seconds

**Type**: Timer  
**Description**: Time to route query to appropriate agent  
**Labels**:
- `agent_type`: Selected agent

**Source**: `QueryMetricsService.java`

**Example values**:
```
query_routing_duration_seconds_count{agent_type="LEGAL_RESEARCH"} 145
query_routing_duration_seconds_sum{agent_type="LEGAL_RESEARCH"} 2.87
query_routing_duration_seconds{agent_type="LEGAL_RESEARCH", quantile="0.95"} 0.05
```

**PromQL examples**:
```promql
# Average routing time
rate(query_routing_duration_seconds_sum[5m]) / rate(query_routing_duration_seconds_count[5m])

# p95 routing latency
histogram_quantile(0.95, sum(rate(query_routing_duration_seconds_bucket[5m])) by (le))
```

---

### Metric: query_processing_duration_seconds

**Type**: Timer  
**Description**: Total query processing time (routing + LLM + response)  
**Labels**:
- `agent_type`: Agent that processed query

**Source**: `QueryMetricsService.java`

**Example values**:
```
query_processing_duration_seconds_count{agent_type="CONTRACT_ANALYSIS"} 82
query_processing_duration_seconds_sum{agent_type="CONTRACT_ANALYSIS"} 287.4
```

---

### Metric: query_complexity_score

**Type**: Gauge  
**Description**: Query complexity score (0-10, higher = more complex)  
**Labels**:
- `agent_type`: Agent type

**Source**: `QueryMetricsService.java` (if implemented)

**Example values**:
```
query_complexity_score{agent_type="ORCHESTRATOR"} 8.5
query_complexity_score{agent_type="GENERAL_LEGAL"} 3.2
```

---

## Document Metrics

### Metric: document_upload_total

**Type**: Counter  
**Description**: Total documents uploaded  
**Labels**:
- `status`: success / failure
- `mime_type`: application/pdf, application/docx, etc.

**Source**: `DocumentMetricsService.java`

**Example values**:
```
document_upload_total{status="success", mime_type="application/pdf"} 234
document_upload_total{status="failure", mime_type="application/pdf"} 12
```

**PromQL examples**:
```promql
# Upload rate
sum(rate(document_upload_total{status="success"}[5m])) * 60

# Failure rate
sum(rate(document_upload_total{status="failure"}[5m])) / sum(rate(document_upload_total[5m])) * 100
```

---

### Metric: document_processing_duration_seconds

**Type**: Timer  
**Description**: Time to process document (extract + chunk + embed)  
**Labels**:
- `extraction_strategy`: tika, tesseract, hybrid

**Source**: `DocumentMetricsService.java`

**Example values**:
```
document_processing_duration_seconds_count{extraction_strategy="tika"} 198
document_processing_duration_seconds_sum{extraction_strategy="tika"} 67.3
document_processing_duration_seconds{extraction_strategy="tika", quantile="0.95"} 1.2
```

**PromQL examples**:
```promql
# Average processing time
rate(document_processing_duration_seconds_sum[5m]) / rate(document_processing_duration_seconds_count[5m])

# Processing time by strategy
avg(rate(document_processing_duration_seconds_sum[5m])) by (extraction_strategy)
```

---

## How to Add Custom Metrics

### 1. Inject MeterRegistry

```java
@Service
public class MyService {
    private final MeterRegistry meterRegistry;
    
    public MyService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }
}
```

---

### 2. Create Counter

```java
public void recordEvent(String eventType) {
    Counter.builder("my_events_total")
        .tag("type", eventType)
        .tag("app", "legal-ai-assistant")
        .description("Total events by type")
        .register(meterRegistry)
        .increment();
}
```

---

### 3. Create Timer

```java
public void executeOperation() {
    Timer.Sample sample = Timer.start(meterRegistry);
    
    try {
        // Your operation
        performWork();
    } finally {
        sample.stop(Timer.builder("my_operation_duration_seconds")
            .tag("app", "legal-ai-assistant")
            .register(meterRegistry));
    }
}
```

Or use `@Timed` annotation:
```java
@Timed(value = "my_operation_duration_seconds", description = "Operation duration")
public void executeOperation() {
    performWork();
}
```

---

### 4. Create Gauge

```java
@Bean
public Gauge myGauge(MeterRegistry registry, MyService myService) {
    return Gauge.builder("my_queue_size", myService, MyService::getQueueSize)
        .tag("app", "legal-ai-assistant")
        .description("Current queue size")
        .register(registry);
}
```

---

### 5. Best Practices

**Naming Convention**:
- Use snake_case: `llm_calls_total`, not `llmCallsTotal`
- Include unit suffix: `_seconds`, `_bytes`, `_total`
- Counters end with `_total`: `requests_total`

**Tag Guidelines**:
- Use consistent tag names across metrics
- Avoid high-cardinality tags (e.g., user_id, request_id)
- Limit to 5-10 tags per metric

**Description**:
- Always include description for documentation
- Specify units (seconds, bytes, count)

---

## Common Micrometer Tags

| Tag | Values | Purpose |
|-----|--------|---------|
| `app` | `legal-ai-assistant` | Application identifier |
| `env` | `development`, `staging`, `production` | Environment |
| `instance` | `legal-ai-app-1`, `legal-ai-app-2` | Instance identifier (K8s pod) |
| `version` | `1.0.0`, `1.1.0` | Application version |

**Configuration** (application.yml):
```yaml
management:
  metrics:
    tags:
      app: legal-ai-assistant
      env: ${ENVIRONMENT:development}
      version: ${APP_VERSION:unknown}
```

---

## Metrics Endpoint

**URL**: http://localhost:8080/actuator/prometheus

**Sample output**:
```
# HELP llm_calls_total Total number of LLM calls
# TYPE llm_calls_total counter
llm_calls_total{agent_type="LEGAL_RESEARCH",app="legal-ai-assistant",cached="false",model="gpt-4"} 145.0

# HELP llm_call_duration_seconds LLM call duration
# TYPE llm_call_duration_seconds summary
llm_call_duration_seconds_count{agent_type="LEGAL_RESEARCH",app="legal-ai-assistant",model="gpt-4"} 145.0
llm_call_duration_seconds_sum{agent_type="LEGAL_RESEARCH",app="legal-ai-assistant",model="gpt-4"} 487.3
llm_call_duration_seconds{agent_type="LEGAL_RESEARCH",app="legal-ai-assistant",model="gpt-4",quantile="0.5"} 3.2
```

---

## Troubleshooting

### Metric Not Appearing

**Check 1**: Verify metric is registered
```bash
curl -s http://localhost:8080/actuator/prometheus | grep "my_metric"
```

**Check 2**: Check Prometheus targets
```bash
curl -s http://localhost:9090/api/v1/targets | jq '.data.activeTargets[] | {health, lastError}'
```

**Check 3**: Verify tag cardinality (too many unique tag combinations)
```promql
count(llm_calls_total)
```
If >10,000 series, reduce tag cardinality.

---

### Metric Value Incorrect

**Issue**: Counter not incrementing

**Solution**: Ensure counter is reused (not recreated each time)
```java
// ❌ WRONG: Creates new counter each time
public void increment() {
    Counter.builder("my_counter").register(registry).increment();
}

// ✅ CORRECT: Reuse same counter
private final Counter myCounter = Counter.builder("my_counter").register(registry);

public void increment() {
    myCounter.increment();
}
```

---

## Related Documentation

- [Monitoring Overview](./overview.md) — Metrics collection architecture
- [Grafana Dashboards Guide](./grafana-dashboards.md) — Visualize custom metrics
- [Prometheus Queries Reference](./prometheus-queries.md) — Query custom metrics
- [System Overview](../architecture/overview.md) — Metrics in overall architecture
