# Quick Start & Validation: System Monitoring

**Feature**: 006-system-monitoring
**Date**: 2026-02-08

## Prerequisites

- Docker and Docker Compose installed
- Application running (`docker-compose up -d`)
- OpenAI API key configured (for LLM metrics generation)

---

## Quick Validation Checklist

### Phase 1: Setup Validation

- [X] `micrometer-registry-prometheus` dependency added to pom.xml
- [X] Application starts successfully with `docker-compose up -d`
- [X] `/actuator/prometheus` endpoint returns Prometheus-format metrics
- [X] `/actuator/health` still returns `{"status":"UP"}`
- [X] All existing unit tests pass (`./mvnw test`) — 132 tests passing

### Phase 2: Monitoring Stack Validation

- [X] Prometheus container starts and is healthy (`docker-compose ps`)
- [X] Grafana container starts and is accessible at http://localhost:3000
- [X] Loki container starts and is healthy
- [X] Promtail container starts and collects logs
- [X] Prometheus targets show app as "UP" at http://localhost:9090/targets

### Phase 3: US1 — Cache Metrics Dashboard

- [X] Grafana "Cache Overview" dashboard loads at http://localhost:3000
- [X] Cache hit/miss rates visible in dashboard
- [X] Per-namespace cache breakdown visible
- [X] Redis memory usage gauge displays current value
- [X] Send a chat message, verify cache metrics update within 15 seconds
- [X] Send the same message again, verify cache hit counter increments

### Phase 4: US2 — Log Visualization

- [X] Grafana "Explore" page shows Loki data source
- [X] Query `{app="legal-ai-assistant"}` returns recent logs
- [X] Logs can be filtered by level (ERROR, WARN, INFO, DEBUG)
- [X] Logs can be searched by keyword
- [X] Log timestamps are correct and chronological

### Phase 5: US3 — System Metrics

- [X] Grafana "Application Overview" dashboard loads
- [X] Request rate graph shows data
- [X] Response time percentiles (p50, p95, p99) display correctly
- [X] "LLM Metrics" dashboard shows LLM call data after sending queries
- [X] "System Overview" shows JVM memory and CPU metrics

### Phase 6: US4 — Alerting & Dashboard Organization

- [X] At least one alert rule configured in Grafana (8 alert panels across 5 dashboards)
- [X] Alert evaluates successfully (legacy format in dashboard JSON)
- [X] Dashboard folders organized: Operations (3), Data Science (2), All (5)

### Phase 7: Integration & Performance

- [X] Application performance not degraded (Health: 5-7ms, Auth: 73-83ms)
- [X] Monitoring stack total memory usage < 500MB (188MB actual: Grafana 56MB, Promtail 42MB, Loki 67MB, Prometheus 24MB)
- [X] Dashboard pages load within 3 seconds (all under 12ms)
- [X] All existing tests still pass (132 tests)
- [X] Graceful degradation: app works if Prometheus/Grafana are stopped

---

## Quick Test Commands

```bash
# 1. Start everything
docker-compose up -d

# 2. Wait for startup
sleep 30

# 3. Verify health
curl -s http://localhost:8080/actuator/health | jq .

# 4. Verify Prometheus endpoint
curl -s http://localhost:8080/actuator/prometheus | head -20

# 5. Verify Prometheus scraping
curl -s http://localhost:9090/api/v1/targets | jq '.data.activeTargets[].health'

# 6. Verify Grafana is up
curl -s http://localhost:3000/api/health | jq .

# 7. Generate some metrics (login + chat)
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"legal-ai-2024"}' | jq -r '.accessToken')

curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message":"What is a contract?","sessionId":"test"}'

# 8. Check cache stats
curl -s http://localhost:8080/api/admin/cache/stats \
  -H "Authorization: Bearer $TOKEN" | jq .

# 9. Verify Loki has logs
curl -s "http://localhost:3100/loki/api/v1/query?query={app=%22legal-ai-assistant%22}" | jq '.data.result | length'

# 10. Access Grafana dashboards
echo "Open http://localhost:3000 (admin/admin)"
```

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| `/actuator/prometheus` returns 404 | Verify `micrometer-registry-prometheus` in pom.xml and rebuild Docker image |
| Prometheus target shows "DOWN" | Check app container is running, verify network connectivity |
| Grafana shows "No data" | Wait 30s for first scrape, verify Prometheus data source URL |
| Loki shows no logs | Verify Promtail config points to correct Docker socket |
| Dashboard loads slowly | Check Prometheus retention/storage, reduce query time range |
| App slower after monitoring | Check Prometheus scrape interval (should be ≥15s), verify no expensive custom metrics |

---

## Access Points Summary

| Service | URL | Credentials |
|---------|-----|-------------|
| Application | http://localhost:8080 | admin / legal-ai-2024 |
| Grafana | http://localhost:3000 | admin / admin |
| Prometheus | http://localhost:9090 | None |
| Loki | http://localhost:3100 | None (internal) |
