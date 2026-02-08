# System Architecture Overview

**Legal AI Assistant** — Enterprise-grade multi-agent LLM orchestration system for legal analysis and research.

---

## System Architecture Diagram

```mermaid
graph TB
    subgraph "Client Layer"
        UI[Web Browser]
    end
    
    subgraph "API Layer"
        API[Spring Boot REST API<br/>Port 8080]
    end
    
    subgraph "Service Layer"
        Routing[Agent Routing Service]
        Orch[Agent Orchestrator Service]
        Agent1[Legal Research Agent]
        Agent2[Contract Analysis Agent]
        Agent3[Document Drafting Agent]
        Agent4[General Legal Agent]
        Cache[Cached Services Layer]
    end
    
    subgraph "Data Layer"
        PG[(PostgreSQL<br/>Port 5432)]
        Redis[(Redis Cache<br/>Port 6379)]
        Vector[pgvector<br/>Embeddings]
    end
    
    subgraph "AI Providers"
        OpenAI[OpenAI GPT-4]
        Claude[Anthropic Claude]
        Gemini[Google Gemini]
    end
    
    subgraph "Monitoring"
        Prom[Prometheus<br/>Port 9090]
        Graf[Grafana<br/>Port 3000]
        Loki[Loki<br/>Port 3100]
    end
    
    UI -->|HTTPS/REST| API
    API --> Routing
    Routing -->|Simple Query| Agent1
    Routing -->|Simple Query| Agent2
    Routing -->|Complex Query| Orch
    Orch --> Agent1
    Orch --> Agent2
    Orch --> Agent3
    Orch --> Agent4
    
    Agent1 --> Cache
    Agent2 --> Cache
    Agent3 --> Cache
    Agent4 --> Cache
    
    Cache --> Redis
    Cache --> OpenAI
    Cache --> Claude
    Cache --> Gemini
    
    API --> PG
    Agent1 --> Vector
    Agent2 --> Vector
    PG -.contains.-> Vector
    
    API --> Prom
    Prom --> Graf
    API -.logs.-> Loki
```

---

## Request Lifecycle Sequence

```mermaid
sequenceDiagram
    participant User
    participant API as ChatController
    participant Router as RoutingWorkflow
    participant Agent as LegalResearchAgent
    participant Cache as CachedAgentService
    participant LLM as OpenAI GPT-4
    participant DB as PostgreSQL
    
    User->>API: POST /api/chat/stream<br/>{message, sessionId}
    API->>Router: determineAgentFromQuery(message)
    Router->>Router: Analyze keywords<br/>(case law, contract, draft)
    Router-->>API: AgentType.LEGAL_RESEARCH
    
    API->>Agent: executeAgentTask(message, context)
    Agent->>Cache: Check cache (key: query hash)
    
    alt Cache Hit
        Cache-->>Agent: Return cached response
    else Cache Miss
        Cache->>LLM: Generate response
        LLM-->>Cache: LLM response
        Cache->>Cache: Store in Redis (TTL 24h)
        Cache-->>Agent: LLM response
    end
    
    Agent->>DB: Store conversation history
    Agent-->>API: Streaming response
    API-->>User: SSE stream chunks
```

---

## Docker Compose Deployment Topology

```mermaid
graph LR
    subgraph "Docker Network: legal-ai-net"
        App[legal-ai-app<br/>Spring Boot<br/>:8080]
        DB[(legal-ai-postgres<br/>PostgreSQL 16<br/>:5432)]
        Cache[(legal-ai-redis<br/>Redis 7<br/>:6379)]
        
        subgraph "Monitoring Stack"
            Prom[legal-ai-prometheus<br/>Prometheus<br/>:9090]
            Graf[legal-ai-grafana<br/>Grafana<br/>:3000]
            Loki[legal-ai-loki<br/>Loki<br/>:3100]
            Promtail[legal-ai-promtail<br/>Log Collector]
        end
    end
    
    App -->|SQL| DB
    App -->|Cache| Cache
    App -.scrape metrics.-> Prom
    App -.JSON logs.-> Promtail
    
    Prom --> Graf
    Promtail --> Loki
    Loki --> Graf
    
    Client[External Client<br/>Browser/API] -->|HTTP :8080| App
    DevOps[DevOps User] -->|HTTP :3000| Graf
    DevOps -->|HTTP :9090| Prom
```

---

## Component Inventory

| Component | Technology | Version | Purpose | Port |
|-----------|------------|---------|---------|------|
| **API Server** | Spring Boot | 3.5.9 | REST API, SSE streaming | 8080 |
| **Database** | PostgreSQL + pgvector | 16 + 0.5.1 | Primary data store, vector search | 5432 |
| **Cache** | Redis | 7-alpine | Distributed caching, rate limiting | 6379 |
| **Metrics** | Prometheus | v2.52.0 | Time-series metrics storage | 9090 |
| **Dashboards** | Grafana | 10.4.3 | Metrics visualization | 3000 |
| **Logs** | Loki | 2.9.7 | Log aggregation | 3100 |
| **Log Collector** | Promtail | 2.9.7 | Docker log scraping | N/A |
| **AI Model 1** | OpenAI GPT-4 | API | Primary LLM | API |
| **AI Model 2** | Anthropic Claude | API | PDF extraction, backup LLM | API |
| **AI Model 3** | Google Gemini | API | PDF extraction, multimodal | API |

---

## Data Flow Overview

### 1. User Query Flow

```
User Request → Authentication → Rate Limiting → Agent Routing → Cache Check → LLM Inference → Response Streaming
```

**Steps**:
1. **Authentication**: JWT token or session validation
2. **Rate Limiting**: LoginAttemptService (5 attempts, 15-min lockout)
3. **Agent Routing**: RoutingWorkflow determines agent based on keywords
4. **Cache Check**: CachedAgentService queries Redis by (query hash + agent type)
5. **LLM Inference**: If cache miss, call OpenAI/Claude/Gemini
6. **Response Streaming**: SSE stream chunks to client
7. **Persistence**: Store conversation in PostgreSQL

### 2. Document Upload Flow

```
File Upload → Validation → PDF Extraction → Chunking → Embedding → Vector Storage → RAG Retrieval
```

**Steps**:
1. **Upload**: `POST /api/sessions/{sessionId}/documents` (max 10MB)
2. **Validation**: File type, size, ownership
3. **PDF Extraction**: Strategy auto-select (Tika → Claude → OpenAI → Gemini)
4. **Chunking**: 1000-char chunks, 200-char overlap
5. **Embedding**: OpenAI text-embedding-3-small (1536 dimensions)
6. **Storage**: pgvector with HNSW index
7. **RAG Retrieval**: Top-K similarity search (K=5, threshold=0.7)

### 3. Caching Flow

```
Query → Hash Key → Redis Lookup → [HIT: Return cached] OR [MISS: LLM call → Cache store → Return fresh]
```

**Cache Namespaces**:
- `cache:legal-ai:chat:{hash}` — Chat responses (TTL 24h)
- `cache:legal-ai:agent:{agentType}:{hash}` — Agent results (TTL 24h)
- `cache:legal-ai:analysis:{analysisType}:{docHash}` — Contract analysis (TTL 7d)
- `cache:legal-ai:documents:{sessionId}:{docId}` — Document embeddings (TTL 30d)

### 4. Monitoring Data Flow

```
Application Metrics → Prometheus (scrape /actuator/prometheus every 15s)
Application Logs → Docker JSON → Promtail → Loki
Grafana Dashboards → Query (Prometheus + Loki datasources)
```

---

## Key Design Patterns

| Pattern | Implementation | Purpose |
|---------|----------------|---------|
| **Strategy Pattern** | `PDFExtractionStrategy` interface with Tika, Claude, OpenAI, Gemini implementations | Switch PDF extraction methods |
| **Cache-Aside** | `CachedAgentService`, `CachedChatService` check Redis before LLM | Reduce API costs, improve latency |
| **Factory Pattern** | `AgentFactory` creates agent instances based on `AgentType` enum | Dynamic agent selection |
| **Repository Pattern** | Spring Data JPA repositories for all entities | Abstract data access |
| **Decorator Pattern** | `MaskingJsonGeneratorDecorator` wraps Logstash encoder | Sanitize sensitive logs |
| **Template Method** | Abstract `BaseAgent` with `executeTask()` template | Shared agent behavior |

---

## Security Architecture

### Authentication Flows

| Method | Endpoint | Use Case |
|--------|----------|----------|
| **Session-based** | `POST /login` (form) | Web UI login |
| **JWT Token** | `POST /api/auth/token` (JSON) | API integration |

### Security Layers

1. **Transport**: HTTPS (production), HTTP (dev)
2. **Authentication**: JWT (HS256) + Spring Security session
3. **Authorization**: Role-based (USER, ADMIN)
4. **Rate Limiting**: `LoginAttemptService` (IP-based blocking)
5. **Input Validation**: `@Valid` annotations, SQL injection protection
6. **Password Storage**: BCrypt hashing with legacy plaintext migration
7. **CORS**: Configured for localhost:8080

---

## Performance Characteristics

| Metric | Without Cache | With Cache (Hot) | Target |
|--------|---------------|------------------|--------|
| **Chat Response Time** | 2-5 seconds | 200-500ms | < 3s (P95) |
| **Document Upload** | 5-15 seconds | N/A | < 30s |
| **PDF Extraction** | 10-30 seconds | N/A | < 60s |
| **Vector Search** | 50-200ms | N/A | < 500ms |
| **Cache Hit Rate** | N/A | 60-80% | > 50% |

**Scaling Characteristics**:
- **Horizontal**: Stateless app (session in Redis/DB) → multiple instances behind load balancer
- **Vertical**: JVM heap 2-4GB recommended (increase for heavy document workloads)
- **Database**: pgvector scales to 10M+ vectors with HNSW indexing

---

## System Constraints

| Constraint | Value | Rationale |
|------------|-------|-----------|
| **Max File Upload** | 10 MB | Cloud storage limits, processing time |
| **Max Session Documents** | 10 files | Context window limits (8000 tokens) |
| **JWT Expiry** | 1 hour | Security vs UX balance |
| **Rate Limit** | 5 failed logins / 15 min | Brute force protection |
| **Cache TTL (Chat)** | 24 hours | Balance freshness vs cost |
| **Cache TTL (Analysis)** | 7 days | Contract analysis results stable |
| **Prometheus Retention** | 15 days | Disk space vs trend analysis |
| **Loki Retention** | 30 days | Compliance + troubleshooting window |

---

## Technology Stack Summary

### Backend

- **Runtime**: Java 25 (Eclipse Temurin)
- **Framework**: Spring Boot 3.5.9
- **Build**: Maven 3.x
- **ORM**: Spring Data JPA + Hibernate
- **Security**: Spring Security 6.x
- **Validation**: Jakarta Validation
- **JSON**: Jackson
- **Logging**: Logback + Logstash Encoder

### Data Stores

- **Primary DB**: PostgreSQL 16
- **Vector Store**: pgvector 0.5.1 (HNSW index)
- **Cache**: Redis 7 (Alpine)
- **Session Store**: Spring Session (JDBC-backed)

### AI/ML

- **LLM Provider 1**: OpenAI (gpt-4o, text-embedding-3-small)
- **LLM Provider 2**: Anthropic (Claude Sonnet 4)
- **LLM Provider 3**: Google (Gemini 2.0 Flash)
- **PDF Parsing**: Apache Tika 2.9.2 + AI Vision APIs

### Monitoring

- **Metrics**: Micrometer 1.15.7 → Prometheus v2.52.0
- **Logs**: Logback → Promtail 2.9.7 → Loki 2.9.7
- **Visualization**: Grafana 10.4.3
- **Health Checks**: Spring Actuator

### DevOps

- **Containerization**: Docker + Docker Compose
- **Orchestration**: Kubernetes 1.28+ (production)
- **CI/CD**: Maven lifecycle hooks

---

## Related Documentation

- [Multi-Agent System](./multi-agent-system.md) — Agent types, routing, orchestration
- [RAG Pipeline](./rag-pipeline.md) — Document ingestion, embedding, retrieval
- [Caching Layer](./caching-layer.md) — Redis namespaces, patterns, metrics
- [Security Model](./security-model.md) — Authentication, authorization, rate limiting
- [PDF Extraction](./pdf-extraction.md) — Extraction strategies, OCR, auto mode

---

## Quick Reference Links

- [Getting Started](../getting-started/local-setup.md) — Set up local environment
- [API Reference](../api/reference.md) — All 35 endpoints
- [Configuration](../configuration/reference.md) — 80+ properties
- [Monitoring](../monitoring/grafana-dashboards.md) — 5 dashboards guide
