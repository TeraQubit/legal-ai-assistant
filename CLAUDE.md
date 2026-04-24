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
- JavaScript (ES2020+, browser-native), CSS3, HTML5 + marked.js v11.1.1 (existing), highlight.js v11.9.0 (existing), DOMPurify v3.x (new CDN addition) (009-response-rendering)
- N/A (no backend changes — localStorage for message history is existing) (009-response-rendering)
- JavaScript (ES2020+, browser-native) — no build step + marked.js 11.1.1 (CDN), highlight.js 11.9.0 (CDN), DOMPurify 3.2.4 (CDN) (010-markdown-rendering)
- N/A (localStorage for conversation history — existing) (010-markdown-rendering)
- Java 25 with Spring Boot 3.5.9 + Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Thymeleaf (011-business-employment-qa)
- PostgreSQL 16 with pgvector (existing, no changes needed) (011-business-employment-qa)
- Java 25 with Spring Boot 3.5.9 + Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Spring AI Tika Document Reader, Thymeleaf (012-document-risk-detection)
- PostgreSQL 16 with pgvector (existing, no changes); in-memory SessionDocumentStore for uploaded documents (012-document-risk-detection)
- Java 25 (existing project — Spring Boot 3.5.9-SNAPSHOT) + Spring AI 1.1.0 (ChatModel abstraction; OpenAI GPT-4o already wired as `primaryChatModel`); Spring Web, Spring Data JPA, Spring Session Redis, Spring Cache (Redis); marked.js + highlight.js + DOMPurify for front-end markdown rendering (existing); Thymeleaf for server-rendered pages (existing) (013-bilingual-legal-analysis)
- PostgreSQL 16 with pgvector (existing; used for embeddings + `SessionDocument`), Redis 7 (existing; session + cache). No schema changes required beyond additive columns on `SessionDocument`. (013-bilingual-legal-analysis)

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
- 013-bilingual-legal-analysis: Added Java 25 (existing project — Spring Boot 3.5.9-SNAPSHOT) + Spring AI 1.1.0 (ChatModel abstraction; OpenAI GPT-4o already wired as `primaryChatModel`); Spring Web, Spring Data JPA, Spring Session Redis, Spring Cache (Redis); marked.js + highlight.js + DOMPurify for front-end markdown rendering (existing); Thymeleaf for server-rendered pages (existing)
- 012-document-risk-detection: Added Java 25 with Spring Boot 3.5.9 + Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Spring AI Tika Document Reader, Thymeleaf
- 011-business-employment-qa: Added Java 25 with Spring Boot 3.5.9 + Spring AI 1.1.0, OpenAI GPT (via Spring AI ChatModel), Thymeleaf


<!-- MANUAL ADDITIONS START -->
<!-- MANUAL ADDITIONS END -->
