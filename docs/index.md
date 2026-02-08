# Legal AI Assistant — Documentation Hub

**Version**: 1.0.0 | **Last Updated**: February 8, 2026

## Project Summary

The Legal AI Assistant is an enterprise-grade AI-powered legal analysis platform built with Spring Boot 3.5.9 and Java 25. It provides intelligent contract analysis, legal research capabilities, and document drafting through a multi-agent orchestration system powered by OpenAI, Anthropic Claude, and Google Gemini models.

**Key Features**:
- **Multi-Agent System**: 5 specialized AI agents (Legal Research, Contract Analysis, Document Drafting, General Legal, Orchestrator) with intelligent routing
- **RAG Pipeline**: Retrieval-Augmented Generation with pgvector, HNSW indexing, and multi-tier memory management
- **Distributed Caching**: Redis-based caching with distributed locking for high-performance query responses
- **PDF Extraction**: Hybrid OCR system supporting Tika, Claude, OpenAI, and Gemini extraction strategies
- **Security**: JWT + session-based authentication, rate limiting, password migration support
- **Monitoring**: Prometheus metrics, Grafana dashboards, Loki log aggregation, custom application metrics

---

## Quick Links

| Category | Link | Description |
|----------|------|-------------|
| **🚀 Get Started** | [Local Setup](./getting-started/local-setup.md) | Set up full local environment in 60 minutes |
| **📐 Architecture** | [System Overview](./architecture/overview.md) | System architecture, components, data flows |
| **📊 Monitoring** | [Grafana Dashboards](./monitoring/grafana-dashboards.md) | Access and use monitoring dashboards |
| **⚙️ Configuration** | [Reference](./configuration/reference.md) | Complete property reference (97 settings across 24 categories) |
| **🔌 API** | [API Reference](./api/reference.md) | All 35 endpoints with curl examples |
| **🔧 Troubleshooting** | [Common Issues](./troubleshooting.md) | Solutions to 12+ common problems |

---

## Table of Contents

### Getting Started

- [Prerequisites](./getting-started/prerequisites.md) — Required tools: Java 25, Docker, Maven, verification commands
- [Local Setup Guide](./getting-started/local-setup.md) — Full Docker Compose setup with all 7 services (App, PostgreSQL, Redis, Prometheus, Grafana, Loki, Promtail)
- [Minimal Setup Guide](./getting-started/minimal-setup.md) — Lightweight setup (App + PostgreSQL only) for development

### Architecture

- [System Overview](./architecture/overview.md) — High-level architecture with 3 Mermaid diagrams (system topology, request lifecycle, deployment)
- [Multi-Agent System](./architecture/multi-agent-system.md) — Agent types, routing logic, orchestration workflows, adding new agents
- [RAG Pipeline](./architecture/rag-pipeline.md) — Ingestion → chunking → embedding → vector storage → retrieval → context building
- [Caching Layer](./architecture/caching-layer.md) — Redis namespaces, cache-aside pattern, distributed locking, metrics
- [Security Model](./architecture/security-model.md) — JWT/session auth, rate limiting, encryption, RBAC, audit logging
- [PDF Extraction](./architecture/pdf-extraction.md) — Hybrid strategy (Tika native + Tesseract OCR), text cleaning, metadata extraction

### Monitoring

- [Monitoring Stack Overview](./monitoring/overview.md) — Prometheus + Grafana + Loki + Promtail architecture, data flows, access URLs
- [Grafana Dashboards Guide](./monitoring/grafana-dashboards.md) — 5 dashboards: System, Cache, Log, Application, LLM Metrics (panel-by-panel guide)
- [Prometheus Queries Reference](./monitoring/prometheus-queries.md) — PromQL examples: JVM health, HTTP performance, cache metrics, LLM metrics
- [Loki Log Queries Guide](./monitoring/loki-log-queries.md) — LogQL syntax, filtering by level/container, error searches, rate calculations
- [Custom Metrics Reference](./monitoring/custom-metrics.md) — Application-defined metrics from LlmMetricsService, QueryMetricsService, CacheMetricsService

### Configuration

- [Configuration Reference](./configuration/reference.md) — Complete property reference: 97 properties across 24 categories (Database, AI Models, PDF Extraction, Redis, Cache, JWT, pgvector, RAG, Memory, Actuator, Logging, etc.)

### API

- [Authentication Guide](./api/authentication.md) — Session-based and JWT token authentication flows, curl examples for login, token obtain/use/refresh
- [API Reference](./api/reference.md) — All 35 endpoints grouped by controller (Chat, Auth, Contract Analysis, Session Documents, Admin, Cache, Actuator) with curl examples

### Troubleshooting

- [Troubleshooting Guide](./troubleshooting.md) — 17 common issues with Symptom → Cause → Resolution format: Setup (port conflicts, connection failures, API keys), Runtime (OOM, file upload, session timeout, rate limits), Monitoring (Grafana, Prometheus, Loki), Performance (slow responses, memory), Database (pgvector, connection pool), LLM (rate limits)

---

## Technology Stack

| Layer | Technology | Version | Purpose |
|-------|------------|---------|---------|
| **Runtime** | Java (Eclipse Temurin) | 25 | JVM runtime |
| **Framework** | Spring Boot | 3.5.9 | Application framework |
| **Build** | Maven | 3.x | Dependency management and build |
| **Database** | PostgreSQL | 16 | Primary relational database |
| **Vector Store** | pgvector | 0.5.1 | Vector similarity search |
| **Cache** | Redis | 7-alpine | Distributed caching |
| **AI Models** | OpenAI GPT-4, Anthropic Claude, Google Gemini | Latest | LLM inference |
| **PDF Parsing** | Apache Tika + AI Vision | 2.9.2 + API | Document extraction |
| **Metrics** | Micrometer + Prometheus | 1.15.7 + v2.52.0 | Metrics collection |
| **Logging** | Logback + Logstash Encoder | 8.2 | Structured JSON logging |
| **Visualization** | Grafana | 10.4.3 | Metrics dashboards |
| **Log Aggregation** | Loki + Promtail | 2.9.7 | Centralized log storage |
| **Container** | Docker + Docker Compose | Latest | Service orchestration |
| **Orchestration** | Kubernetes | 1.28+ | Production deployment |

---

## Documentation Standards

- **Diagrams**: All architecture diagrams use Mermaid (GitHub-native rendering)
- **Code Examples**: All curl examples are copy-pasteable and tested against running instance
- **Links**: All internal references use relative paths for portability
- **Versioning**: Documentation kept in sync with application version via git tags

---

## Contributing

When updating documentation:

1. **File Location**: Place docs in appropriate subdirectory (`architecture/`, `getting-started/`, etc.)
2. **Update Index**: Add new docs to this index.md table of contents
3. **Cross-References**: Use relative links (`../category/file.md`)
4. **Mermaid Diagrams**: Test rendering on GitHub preview before committing
5. **Configuration Updates**: Update `configuration/reference.md` when adding new properties
6. **API Changes**: Update `api/reference.md` when adding/modifying endpoints

---

## Need Help?

- **Quick Setup Issue**: Check [Troubleshooting Guide](./troubleshooting.md)
- **Architecture Question**: Browse [Architecture](./architecture/overview.md) section
- **Configuration Lookup**: See [Configuration Reference](./configuration/reference.md)
- **API Integration**: Follow [API Reference](./api/reference.md) with curl examples
- **GitHub Issues**: [Legal AI Assistant Issues](https://github.com/advansys/legal-ai-assistant/issues)

---

**License**: Proprietary | **Copyright**: © 2026 Advansys
