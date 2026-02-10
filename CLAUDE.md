# legal-ai-assistant Development Guidelines

Auto-generated from all feature plans. Last updated: 2026-01-27

## Active Technologies
- Java 25 (existing project uses Java 25 with Spring Boot 3.5.9) (003-enterprise-infrastructure)
- PostgreSQL 16 with pgvector (existing) (003-enterprise-infrastructure)
- Kubernetes YAML manifests (API version apps/v1, v1, networking.k8s.io/v1) (004-kubernetes-deployment)
- Java 25 (existing project) + Spring Boot 3.5.x, Spring Data Redis, Spring Session Redis, Spring Cache, Lettuce (Redis client) (005-redis-caching)
- PostgreSQL 16 with pgvector (existing), Redis 7.x (new) (005-redis-caching)
- Java 25 (existing project) + Spring Boot 3.5.9-SNAPSHOT + Spring Boot Actuator (existing), Micrometer (existing, transitive), micrometer-registry-prometheus (new), Grafana 10.x (new), Prometheus 2.x (new), Loki 2.x (new), Promtail (new) (006-system-monitoring)
- Prometheus TSDB for metrics (15-day default retention), Loki for logs (30-day retention) (006-system-monitoring)
- Markdown with Mermaid diagram notation (documentation-only feature) + None (documentation only — no code dependencies) (007-system-documentation)
- N/A (markdown files in repository) (007-system-documentation)
- Java 25 with Spring Boot 3.5.9-SNAPSHOT + Spring AI 1.1.0, Spring Boot Starter Web, OpenAI GPT-4o (via Spring AI) (008-response-formatting)
- N/A (no new storage requirements — formatting is prompt-level only) (008-response-formatting)

- Java 25 + Spring Boot 3.5.9, Spring AI 1.1.0, PostgreSQL, pgvector (002-contract-analysis-engine)

## Project Structure

```text
src/
tests/
```

## Commands

# Add commands for Java 25

## Code Style

Java 25: Follow standard conventions

## Recent Changes
- 008-response-formatting: Added Java 25 with Spring Boot 3.5.9-SNAPSHOT + Spring AI 1.1.0, Spring Boot Starter Web, OpenAI GPT-4o (via Spring AI)
- 007-system-documentation: Added Markdown with Mermaid diagram notation (documentation-only feature) + None (documentation only — no code dependencies)
- 006-system-monitoring: Added Java 25 (existing project) + Spring Boot 3.5.9-SNAPSHOT + Spring Boot Actuator (existing), Micrometer (existing, transitive), micrometer-registry-prometheus (new), Grafana 10.x (new), Prometheus 2.x (new), Loki 2.x (new), Promtail (new)


<!-- MANUAL ADDITIONS START -->
<!-- MANUAL ADDITIONS END -->
