# Loki Log Queries Guide

**LogQL syntax** — Query language for searching and analyzing logs with Grafana Loki.

---

## LogQL Syntax Overview

### Query Structure

```
{label_selector} |= "search_text" | json | filter_expression
```

**Components**:
1. **Label selector** (required): `{job="docker", level="ERROR"}`
2. **Line filter**: `|= "text"` (contains), `!= "text"` (excludes)
3. **Parser**: `| json`, `| logfmt`, `| regexp`
4. **Filter expression**: `| level="ERROR"`, `| status_code >= 500`

---

## Label Filters

### Basic Label Matching

**Single label**:
```logql
{job="docker"}
```

**Multiple labels (AND)**:
```logql
{job="docker", level="ERROR"}
```

**Label regex**:
```logql
{job="docker", level=~"ERROR|WARN"}
```

**Negative match**:
```logql
{job="docker", level!="DEBUG"}
```

---

### Available Labels

| Label | Values | Source |
|-------|--------|--------|
| `job` | `docker` | Promtail job name |
| `container` | `legal-ai-app`, `legal-ai-postgres`, etc. | Docker container name |
| `level` | `ERROR`, `WARN`, `INFO`, `DEBUG`, `TRACE` | Log level (from JSON) |
| `logger_name` | `com.example.service.ChatService`, etc. | Java class name |
| `thread` | `http-nio-8080-exec-1`, etc. | Thread name |

---

## Line Filters

### Contains

**Case-insensitive contains**:
```logql
{job="docker"} |= "error"
```

**Multiple search terms (OR)**:
```logql
{job="docker"} |= "error" or |= "exception"
```

**Multiple terms (AND)**:
```logql
{job="docker"} |= "error" |= "database"
```

---

### Excludes

**Exclude lines**:
```logql
{job="docker"} != "health check"
```

**Exclude multiple**:
```logql
{job="docker"} != "health check" != "actuator"
```

---

### Regex Matching

**Regex match**:
```logql
{job="docker"} |~ "error|exception|failure"
```

**Regex exclude**:
```logql
{job="docker"} !~ "DEBUG|TRACE"
```

---

## JSON Parsing

### Parse JSON Logs

**Extract all fields**:
```logql
{job="docker"} | json
```

**Extract specific fields**:
```logql
{job="docker"} | json level, logger_name, message
```

**Rename extracted fields**:
```logql
{job="docker"} | json log_level=level, class=logger_name
```

---

### Filter on Parsed Fields

**Filter after parsing**:
```logql
{job="docker"} 
| json 
| level="ERROR" 
| logger_name=~".*ChatService"
```

**Numeric comparison**:
```logql
{job="docker"} 
| json 
| status_code >= 500
```

---

## Common Query Patterns

### 1. Find All Errors

```logql
{job="docker", level="ERROR"}
```

---

### 2. Find Errors from Specific Service

```logql
{job="docker", level="ERROR", logger_name=~".*ChatService"}
```

---

### 3. Search for Exception Type

```logql
{job="docker"} |= "NullPointerException"
```

---

### 4. Find Slow Requests (>5 seconds)

```logql
{job="docker"} 
|= "duration" 
| json 
| duration_ms > 5000
```

---

### 5. Find Authentication Failures

```logql
{job="docker"} |= "authentication" |= "failed"
```

Or more specific:
```logql
{job="docker", logger_name=~".*SecurityConfig"} 
|= "failed" 
| json 
| username != ""
```

---

### 6. Find Database Errors

```logql
{job="docker"} 
|= "database" 
|= "error" or |= "exception"
```

---

### 7. Find LLM API Errors

```logql
{job="docker", logger_name=~".*LlmService"} 
| json 
| level=~"ERROR|WARN"
```

---

### 8. Find Rate Limit Errors

```logql
{job="docker"} |= "rate limit" |= "exceeded"
```

---

### 9. Find Timeout Errors

```logql
{job="docker"} |= "timeout" | json | level="ERROR"
```

---

### 10. Find Out of Memory Errors

```logql
{job="docker"} |= "OutOfMemoryError"
```

---

## Aggregation Queries

### Count Logs

**Total log count (last 5 minutes)**:
```logql
count_over_time({job="docker"}[5m])
```

---

**Error count (last hour)**:
```logql
count_over_time({job="docker", level="ERROR"}[1h])
```

---

**Logs per container**:
```logql
sum(count_over_time({job="docker"}[5m])) by (container)
```

---

### Rate Calculations

**Log rate (logs per second)**:
```logql
rate({job="docker"}[5m])
```

---

**Error rate**:
```logql
sum(rate({job="docker", level="ERROR"}[5m]))
```

---

**Error rate by logger**:
```logql
sum(rate({job="docker", level="ERROR"}[5m])) by (logger_name)
```

---

### Top-K Queries

**Top 10 loggers by error count**:
```logql
topk(10, 
  sum(count_over_time({job="docker", level="ERROR"}[1h])) by (logger_name)
)
```

---

**Top 5 error messages**:
```logql
topk(5, 
  sum(count_over_time({job="docker", level="ERROR"}[1h])) by (message)
)
```

---

## Advanced Queries

### Extract Metrics from Logs

**Average request duration**:
```logql
avg_over_time(
  {job="docker"} 
  |= "duration" 
  | json 
  | unwrap duration_ms [5m]
)
```

---

**p95 request duration**:
```logql
quantile_over_time(0.95, 
  {job="docker"} 
  |= "duration" 
  | json 
  | unwrap duration_ms [5m]
)
```

---

**Total bytes transferred**:
```logql
sum_over_time(
  {job="docker"} 
  |= "response_size" 
  | json 
  | unwrap response_size_bytes [1h]
)
```

---

### Pattern Extraction

**Extract user IDs from logs**:
```logql
{job="docker"} 
| regexp "user_id=(?P<user_id>\\d+)" 
| line_format "User: {{.user_id}}"
```

---

**Extract HTTP status codes**:
```logql
{job="docker"} 
| regexp "status=(?P<status>\\d{3})" 
| status >= "400"
```

---

### Multi-line Logs (Stack Traces)

**Find stack traces**:
```logql
{job="docker"} 
|= "Exception" 
| json 
| level="ERROR"
```

**Note**: Loki doesn't natively support multi-line aggregation. Use Grafana's "Show context" feature to view surrounding lines.

---

## Time Range Queries

### Specific Time Windows

**Last 5 minutes**:
```logql
{job="docker", level="ERROR"}[5m]
```

---

**Last 1 hour**:
```logql
{job="docker", level="ERROR"}[1h]
```

---

**Last 24 hours**:
```logql
{job="docker", level="ERROR"}[24h]
```

---

### Absolute Time Range

Use Grafana time picker for absolute ranges:
- From: `2026-02-08 14:00:00`
- To: `2026-02-08 15:00:00`

---

## Formatting Output

### Line Format

**Custom format**:
```logql
{job="docker"} 
| json 
| line_format "{{.timestamp}} [{{.level}}] {{.logger_name}} - {{.message}}"
```

---

**Include labels**:
```logql
{job="docker"} 
| json 
| line_format "{{__timestamp__}} [{{.container}}] {{.message}}"
```

---

### Label Format

**Add computed labels**:
```logql
{job="docker"} 
| json 
| label_format severity=`{{if eq .level "ERROR"}}high{{else}}low{{end}}`
```

---

## Debugging Queries

### 1. Check if Logs are Being Ingested

```logql
{job="docker"}
```
**Expected**: Should return recent logs. If empty, Promtail may not be running.

---

### 2. Check Available Labels

In Grafana Explore:
1. Select Loki datasource
2. Use label browser (dropdown next to query)
3. Inspect available labels and values

Or via API:
```bash
curl -G http://localhost:3100/loki/api/v1/labels
curl -G http://localhost:3100/loki/api/v1/label/job/values
```

---

### 3. Sample Recent Logs

```logql
{job="docker"} | limit 10
```

---

### 4. Verify JSON Parsing

```logql
{job="docker"} 
| json 
| line_format "Level: {{.level}}, Logger: {{.logger_name}}"
```

If fields are empty, JSON structure may not match expected format.

---

## Performance Tips

### 1. Always Use Label Filters

**❌ Slow** (no label filter):
```logql
{} |= "ERROR"
```

**✅ Fast** (label filter first):
```logql
{job="docker", level="ERROR"}
```

---

### 2. Limit Time Range

**❌ Slow** (querying 7 days):
```logql
{job="docker", level="ERROR"}[7d]
```

**✅ Fast** (query 1 hour):
```logql
{job="docker", level="ERROR"}[1h]
```

---

### 3. Use Specific Labels

**❌ Slow** (broad label):
```logql
{job="docker"} |= "ChatService"
```

**✅ Fast** (specific label):
```logql
{job="docker", logger_name=~".*ChatService"}
```

---

### 4. Limit Result Count

```logql
{job="docker", level="ERROR"} | limit 100
```

---

## Alerting with LogQL

### Example Alert Rules

**High error rate**:
```logql
sum(rate({job="docker", level="ERROR"}[5m])) > 1
```
**Threshold**: >1 error per second

---

**Authentication failure spike**:
```logql
sum(rate({job="docker"} |= "authentication failed"[5m])) > 0.1
```
**Threshold**: >0.1 failed logins per second

---

**Database connection errors**:
```logql
count_over_time({job="docker"} |= "Connection refused" |= "database"[5m]) > 5
```
**Threshold**: >5 connection errors in 5 minutes

---

**Out of memory**:
```logql
count_over_time({job="docker"} |= "OutOfMemoryError"[5m]) > 0
```
**Threshold**: Any OOM error

---

## Grafana Explore Tips

### 1. Use Live Tail

Click **Live** button in Explore to stream logs in real-time (similar to `tail -f`).

---

### 2. Show Context

Click on any log line → **Show context** → View surrounding logs (before/after).

---

### 3. Copy LogQL

Use **Split** button to compare multiple queries side-by-side.

---

### 4. Export Results

Click **Inspect** → **Data** → **Download CSV** to export logs.

---

## Common Use Cases

### Investigation: Find Root Cause of Error

**Step 1**: Find error timestamp
```logql
{job="docker", level="ERROR"} |= "NullPointerException"
```

**Step 2**: Get context (5 minutes before/after)
```logql
{job="docker", logger_name=~".*ChatService"}
```
Use time range: `[error_time - 5m, error_time + 5m]`

**Step 3**: Check related services
```logql
{job="docker", container=~"legal-ai-postgres|legal-ai-redis"}
```

---

### Investigation: Slow Request Debugging

**Step 1**: Find slow requests
```logql
{job="docker"} 
|= "duration" 
| json 
| duration_ms > 5000
```

**Step 2**: Extract request IDs
```logql
{job="docker"} 
|= "duration" 
| json 
| duration_ms > 5000 
| line_format "{{.request_id}}"
```

**Step 3**: Trace request lifecycle
```logql
{job="docker"} |= "request_id=<extracted_id>"
```

---

### Monitoring: Error Patterns Over Time

**Dashboard panel** (error count by hour):
```logql
sum(count_over_time({job="docker", level="ERROR"}[1h])) by (logger_name)
```

**Time range**: Last 24 hours  
**Visualization**: Bar chart or time series

---

## Related Documentation

- [Monitoring Overview](./overview.md) — Loki architecture and Promtail configuration
- [Grafana Dashboards Guide](./grafana-dashboards.md) — Log Overview dashboard
- [Prometheus Queries Reference](./prometheus-queries.md) — Metrics-based monitoring
- [Custom Metrics Reference](./custom-metrics.md) — Application metrics
