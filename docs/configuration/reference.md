# Configuration Reference

**Complete configuration guide** — All application properties from `application.properties`, environment variables, default values, and descriptions.

---

## Configuration Overview

The primary configuration file is `src/main/resources/application.properties`. Properties can be overridden via:

1. **Environment variables** — Spring Boot auto-maps (e.g., `REDIS_HOST` for `${REDIS_HOST:localhost}`)
2. **`.env` file** — Loaded by Docker Compose and some IDE plugins
3. **Command-line arguments** — `--property.name=value`
4. **Profile-specific files** — `application-{profile}.properties`

---

## Environment Variables

### Required Variables

| Variable | Type | Purpose | Example |
|----------|------|---------|---------|
| `OPENAI_API_KEY` | String | OpenAI API key (primary LLM provider) | `sk-proj-...` |

### Optional Variables

| Variable | Type | Purpose | Default |
|----------|------|---------|---------|
| `ANTHROPIC_API_KEY` | String | Claude API key (optional LLM provider) | `test` |
| `GOOGLE_AI_GEMINI_API_KEY` | String | Gemini API key (optional LLM provider) | None |
| `JWT_SECRET` | String | Secret key for JWT token signing (min 256 bits) | `dev-secret-please-change-32-characters` |
| `JWT_EXPIRATION_MS` | Long | JWT token expiration in milliseconds | `3600000` (1 hour) |
| `REDIS_HOST` | String | Redis hostname | `localhost` |
| `REDIS_PORT` | Integer | Redis port | `6379` |
| `REDIS_PASSWORD` | String | Redis password | (empty) |
| `REDIS_DATABASE` | Integer | Redis database index | `0` |
| `REDIS_TIMEOUT` | Integer | Redis command timeout (ms) | `2000` |
| `REDIS_MAX_CONNECTIONS` | Integer | Max Redis connections | `10` |
| `REDIS_SSL_ENABLED` | Boolean | Enable Redis SSL/TLS | `false` |
| `CACHE_ENV` | String | Cache environment label (used in key prefixes) | `local` |
| `SESSION_NAMESPACE` | String | Redis session namespace | `legal-ai:{CACHE_ENV}:session` |
| `DOCUMENT_STORAGE_PATH` | String | Document upload storage directory | `./uploads/legal-documents` |
| `SESSION_DOCUMENT_PATH` | String | Session document storage directory | `./uploads/session-documents` |

**Setup**:
```bash
# Create .env file in project root
cat > .env << 'EOF'
OPENAI_API_KEY=sk-proj-your-openai-key
JWT_SECRET=your-secure-secret-key-at-least-256-bits
# Optional overrides:
# ANTHROPIC_API_KEY=sk-ant-your-key
# GOOGLE_AI_GEMINI_API_KEY=your-gemini-key
# REDIS_HOST=localhost
EOF
```

---

## Application Properties

### 1. Application Identity

```properties
spring.application.name=legal-ai-assistant
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.application.name` | String | `legal-ai-assistant` | Application name used in metrics tags and logging |

---

### 2. Database Configuration

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/legal_ai
spring.datasource.username=postgres
spring.datasource.password=postgres
spring.datasource.driver-class-name=org.postgresql.Driver
spring.docker.compose.enabled=false
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.datasource.url` | String | `jdbc:postgresql://localhost:5432/legal_ai` | JDBC connection URL |
| `spring.datasource.username` | String | `postgres` | Database username |
| `spring.datasource.password` | String | `postgres` | Database password |
| `spring.datasource.driver-class-name` | String | `org.postgresql.Driver` | JDBC driver class |
| `spring.docker.compose.enabled` | Boolean | `false` | Disable Spring Boot Docker Compose auto-configuration |

---

### 3. JPA/Hibernate Configuration

```properties
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.properties.hibernate.format_sql=true
```

| Property | Type | Default | Valid Values | Description |
|----------|------|---------|--------------|-------------|
| `spring.jpa.hibernate.ddl-auto` | String | `update` | `none`, `validate`, `update`, `create`, `create-drop` | Schema generation strategy |
| `spring.jpa.show-sql` | Boolean | `false` | `true`, `false` | Log SQL statements to console |
| `spring.jpa.properties.hibernate.dialect` | String | `PostgreSQLDialect` | — | Hibernate SQL dialect |
| `spring.jpa.properties.hibernate.format_sql` | Boolean | `true` | `true`, `false` | Pretty-print SQL in logs |

**Production recommendation**: Set `spring.jpa.hibernate.ddl-auto=validate` to prevent auto schema changes.

---

### 4. Flyway Configuration

```properties
spring.flyway.baseline-on-migrate=true
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.flyway.baseline-on-migrate` | Boolean | `true` | Auto-baseline existing database on first Flyway migration |

---

### 5. OpenAI Configuration

```properties
spring.ai.openai.api-key=${OPENAI_API_KEY:}
spring.ai.openai.chat.options.model=gpt-4o
spring.ai.openai.embedding.options.model=text-embedding-3-small
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.ai.openai.api-key` | String | `${OPENAI_API_KEY}` | OpenAI API key |
| `spring.ai.openai.chat.options.model` | String | `gpt-4o` | Chat model (options: `gpt-4o`, `gpt-4-turbo`, `gpt-3.5-turbo`) |
| `spring.ai.openai.embedding.options.model` | String | `text-embedding-3-small` | Embedding model for vector store |

---

### 6. Anthropic/Claude Configuration

```properties
spring.ai.anthropic.api-key=${ANTHROPIC_API_KEY:}
spring.ai.anthropic.chat.options.model=claude-sonnet-4-20250514
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.ai.anthropic.api-key` | String | `${ANTHROPIC_API_KEY}` | Anthropic API key |
| `spring.ai.anthropic.chat.options.model` | String | `claude-sonnet-4-20250514` | Claude model ID |

---

### 7. Google Gemini Configuration

```properties
spring.ai.google.genai.api-key=${GOOGLE_AI_GEMINI_API_KEY:}
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.ai.google.genai.api-key` | String | `${GOOGLE_AI_GEMINI_API_KEY}` | Google AI Studio Gemini API key |

---

### 8. Claude PDF Extraction

```properties
claude.pdf-extraction.enabled=true
claude.pdf-extraction.model=claude-sonnet-4-20250514
claude.pdf-extraction.max-tokens=8192
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `claude.pdf-extraction.enabled` | Boolean | `true` | Enable Claude-based PDF extraction |
| `claude.pdf-extraction.model` | String | `claude-sonnet-4-20250514` | Claude model for extraction |
| `claude.pdf-extraction.max-tokens` | Integer | `8192` | Max tokens for extraction response |

---

### 9. OpenAI PDF Extraction

```properties
openai.pdf-extraction.enabled=true
openai.pdf-extraction.model=gpt-4o
openai.pdf-extraction.max-tokens=8192
openai.pdf-extraction.dpi=150
openai.pdf-extraction.max-pages-per-request=10
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `openai.pdf-extraction.enabled` | Boolean | `true` | Enable OpenAI-based PDF extraction |
| `openai.pdf-extraction.model` | String | `gpt-4o` | GPT model for extraction |
| `openai.pdf-extraction.max-tokens` | Integer | `8192` | Max tokens for extraction response |
| `openai.pdf-extraction.dpi` | Integer | `150` | DPI for PDF-to-image conversion |
| `openai.pdf-extraction.max-pages-per-request` | Integer | `10` | Max pages per API request |

---

### 10. Gemini PDF Extraction

```properties
gemini.pdf-extraction.enabled=true
gemini.pdf-extraction.model=gemini-2.0-flash
gemini.pdf-extraction.max-tokens=32768
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `gemini.pdf-extraction.enabled` | Boolean | `true` | Enable Gemini-based PDF extraction |
| `gemini.pdf-extraction.model` | String | `gemini-2.0-flash` | Gemini model for extraction |
| `gemini.pdf-extraction.max-tokens` | Integer | `32768` | Max tokens for extraction response |

---

### 11. Document Extraction Strategy

```properties
extraction.default-strategy=gemini
extraction.min-text-threshold=50
```

| Property | Type | Default | Valid Values | Description |
|----------|------|---------|--------------|-------------|
| `extraction.default-strategy` | String | `gemini` | `auto`, `tika`, `claude`, `openai`, `gemini` | Default PDF extraction strategy |
| `extraction.min-text-threshold` | Integer | `50` | Any positive integer | Minimum characters for Tika text to be considered valid (below this, falls back to AI extraction in `auto` mode) |

**Strategy descriptions**:
- `auto` — Tries Tika first, falls back to AI extraction for poor quality
- `tika` — Apache Tika only (fast, for text-based docs)
- `claude` — Claude AI for PDF-to-Markdown (best quality)
- `openai` — GPT-4o for PDF-to-Markdown (converts PDF to images)
- `gemini` — Google Gemini for PDF-to-Markdown (native PDF support)

---

### 12. Session Configuration

```properties
server.servlet.session.timeout=30m
spring.session.store-type=redis
spring.session.redis.namespace=${SESSION_NAMESPACE:legal-ai:${CACHE_ENV:local}:session}
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `server.servlet.session.timeout` | Duration | `30m` | HTTP session timeout |
| `spring.session.store-type` | String | `redis` | Session storage backend (`redis`, `jdbc`, `none`) |
| `spring.session.redis.namespace` | String | `legal-ai:{env}:session` | Redis key namespace for sessions |

---

### 13. Redis Configuration

```properties
spring.data.redis.host=${REDIS_HOST:localhost}
spring.data.redis.port=${REDIS_PORT:6379}
spring.data.redis.password=${REDIS_PASSWORD:}
spring.data.redis.database=${REDIS_DATABASE:0}
spring.data.redis.timeout=${REDIS_TIMEOUT:2000}ms
spring.data.redis.lettuce.pool.max-active=${REDIS_MAX_CONNECTIONS:10}
spring.data.redis.ssl.enabled=${REDIS_SSL_ENABLED:false}
```

| Property | Type | Default | Env Variable | Description |
|----------|------|---------|--------------|-------------|
| `spring.data.redis.host` | String | `localhost` | `REDIS_HOST` | Redis server hostname |
| `spring.data.redis.port` | Integer | `6379` | `REDIS_PORT` | Redis server port |
| `spring.data.redis.password` | String | (empty) | `REDIS_PASSWORD` | Redis authentication password |
| `spring.data.redis.database` | Integer | `0` | `REDIS_DATABASE` | Redis database index (0-15) |
| `spring.data.redis.timeout` | Duration | `2000ms` | `REDIS_TIMEOUT` | Command execution timeout |
| `spring.data.redis.lettuce.pool.max-active` | Integer | `10` | `REDIS_MAX_CONNECTIONS` | Maximum active connections in pool |
| `spring.data.redis.ssl.enabled` | Boolean | `false` | `REDIS_SSL_ENABLED` | Enable SSL/TLS for Redis connection |

---

### 14. Cache Configuration

```properties
spring.cache.type=redis
spring.cache.redis.time-to-live=86400000
spring.cache.redis.key-prefix=legal-ai:cache:
spring.cache.redis.use-key-prefix=true
cache.prefix=legal-ai
cache.environment=${CACHE_ENV:local}
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.cache.type` | String | `redis` | Cache implementation (`redis`, `simple`, `none`) |
| `spring.cache.redis.time-to-live` | Long | `86400000` | Default cache TTL in milliseconds (24 hours) |
| `spring.cache.redis.key-prefix` | String | `legal-ai:cache:` | Prefix for all cache keys |
| `spring.cache.redis.use-key-prefix` | Boolean | `true` | Whether to use key prefix |
| `cache.prefix` | String | `legal-ai` | Application-level cache prefix (used by custom cache services) |
| `cache.environment` | String | `local` | Environment label in cache keys (via `CACHE_ENV`) |

---

### 15. JWT Configuration

```properties
jwt.secret=${JWT_SECRET:dev-secret-please-change-32-characters}
jwt.expiration-ms=${JWT_EXPIRATION_MS:3600000}
```

| Property | Type | Default | Env Variable | Description |
|----------|------|---------|--------------|-------------|
| `jwt.secret` | String | `dev-secret-please-change-32-characters` | `JWT_SECRET` | HMAC-SHA256 signing key (minimum 256 bits / 32 characters) |
| `jwt.expiration-ms` | Long | `3600000` | `JWT_EXPIRATION_MS` | Token expiration in milliseconds (1 hour) |

**Security warning**: Change `jwt.secret` to a cryptographically random value of at least 32 characters for any non-development deployment.

---

### 16. Vector Store Configuration (pgvector)

```properties
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536
spring.ai.vectorstore.pgvector.initialize-schema=true
```

| Property | Type | Default | Valid Values | Description |
|----------|------|---------|--------------|-------------|
| `spring.ai.vectorstore.pgvector.index-type` | String | `HNSW` | `HNSW`, `IVFFLAT`, `NONE` | Vector index type |
| `spring.ai.vectorstore.pgvector.distance-type` | String | `COSINE_DISTANCE` | `COSINE_DISTANCE`, `EUCLIDEAN_DISTANCE`, `NEGATIVE_INNER_PRODUCT` | Distance metric |
| `spring.ai.vectorstore.pgvector.dimensions` | Integer | `1536` | — | Embedding dimensions (must match embedding model: 1536 for `text-embedding-3-small`) |
| `spring.ai.vectorstore.pgvector.initialize-schema` | Boolean | `true` | `true`, `false` | Auto-create vector store tables on startup |

---

### 17. Document Upload Configuration

```properties
spring.servlet.multipart.max-file-size=50MB
spring.servlet.multipart.max-request-size=50MB
legal.documents.storage-path=${DOCUMENT_STORAGE_PATH:./uploads/legal-documents}
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spring.servlet.multipart.max-file-size` | DataSize | `50MB` | Maximum file size per upload |
| `spring.servlet.multipart.max-request-size` | DataSize | `50MB` | Maximum total request size |
| `legal.documents.storage-path` | String | `./uploads/legal-documents` | Directory for admin-uploaded legal documents |

---

### 18. RAG Chunking Configuration

```properties
rag.chunking.size=1000
rag.chunking.overlap=200
rag.chunking.min-size=100
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `rag.chunking.size` | Integer | `1000` | Characters per text chunk |
| `rag.chunking.overlap` | Integer | `200` | Overlapping characters between adjacent chunks |
| `rag.chunking.min-size` | Integer | `100` | Minimum chunk size (smaller chunks are discarded) |

---

### 19. RAG Retrieval Configuration

```properties
rag.retrieval.top-k=5
rag.retrieval.similarity-threshold=0.7
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `rag.retrieval.top-k` | Integer | `5` | Number of most-similar chunks to retrieve |
| `rag.retrieval.similarity-threshold` | Double | `0.7` | Minimum cosine similarity score (0.0–1.0) |

---

### 20. Session Document Configuration

```properties
legal.session-documents.storage-path=${SESSION_DOCUMENT_PATH:./uploads/session-documents}
legal.session-documents.max-size=26214400
legal.session-documents.max-per-session=5
legal.session-documents.cleanup-interval=1800000
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `legal.session-documents.storage-path` | String | `./uploads/session-documents` | Directory for user session documents |
| `legal.session-documents.max-size` | Long | `26214400` | Maximum file size in bytes (25 MB) |
| `legal.session-documents.max-per-session` | Integer | `5` | Maximum documents per user session |
| `legal.session-documents.cleanup-interval` | Long | `1800000` | Cleanup interval in milliseconds (30 minutes) |

---

### 21. Contract Analysis Configuration

```properties
contract.analysis.thread-pool-size=10
contract.analysis.job-timeout-minutes=5
contract.analysis.cleanup-interval-minutes=30
contract.analysis.risk.liability-weight=25
contract.analysis.risk.indemnity-weight=25
contract.analysis.risk.termination-weight=15
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `contract.analysis.thread-pool-size` | Integer | `10` | Thread pool size for parallel analysis jobs |
| `contract.analysis.job-timeout-minutes` | Integer | `5` | Maximum time per analysis job before timeout |
| `contract.analysis.cleanup-interval-minutes` | Integer | `30` | Interval for cleaning up completed/expired jobs |
| `contract.analysis.risk.liability-weight` | Integer | `25` | Weight for liability clause risk scoring (0–100) |
| `contract.analysis.risk.indemnity-weight` | Integer | `25` | Weight for indemnity clause risk scoring (0–100) |
| `contract.analysis.risk.termination-weight` | Integer | `15` | Weight for termination clause risk scoring (0–100) |

---

### 22. Memory Management Configuration

```properties
memory.max-context-tokens=8000
memory.short-term-token-budget=3000
memory.session-document-token-budget=2500
memory.episodic-token-budget=1500
memory.long-term-token-budget=1000
memory.working-memory-window-size=10
memory.session-document-threshold=0.3
memory.enable-document-fallback=true
memory.summarization-threshold=20
memory.summarization-enabled=true
memory.always-include-document-headers=true
memory.document-header-token-budget=500
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `memory.max-context-tokens` | Integer | `8000` | Total token budget for LLM context window |
| `memory.short-term-token-budget` | Integer | `3000` | Tokens allocated for recent chat history |
| `memory.session-document-token-budget` | Integer | `2500` | Tokens allocated for session document context |
| `memory.episodic-token-budget` | Integer | `1500` | Tokens allocated for episodic memory (key facts) |
| `memory.long-term-token-budget` | Integer | `1000` | Tokens allocated for long-term memory |
| `memory.working-memory-window-size` | Integer | `10` | Number of recent messages in working memory |
| `memory.session-document-threshold` | Double | `0.3` | Similarity threshold for document relevance |
| `memory.enable-document-fallback` | Boolean | `true` | Fall back to document headers when no relevant chunks found |
| `memory.summarization-threshold` | Integer | `20` | Number of messages before triggering summarization |
| `memory.summarization-enabled` | Boolean | `true` | Enable automatic conversation summarization |
| `memory.always-include-document-headers` | Boolean | `true` | Always include document headers in context regardless of query relevance |
| `memory.document-header-token-budget` | Integer | `500` | Tokens allocated for document headers |

**Token budget allocation** (totals to `max-context-tokens`):
```
max-context-tokens (8000)
├── short-term-token-budget (3000) — Recent chat messages
├── session-document-token-budget (2500) — RAG document context
├── episodic-token-budget (1500) — Key conversation facts
└── long-term-token-budget (1000) — Persistent user preferences
```

---

### 23. Actuator & Monitoring Configuration

```properties
management.endpoints.web.exposure.include=health,info,metrics,caches,prometheus
management.endpoint.health.show-details=always
management.endpoint.health.show-components=always
management.health.db.enabled=true
management.health.redis.enabled=true
management.endpoint.health.probes.enabled=true
management.health.livenessState.enabled=true
management.health.readinessState.enabled=true
management.metrics.enable.cache=true
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `management.endpoints.web.exposure.include` | String | `health,info,metrics,caches,prometheus` | Actuator endpoints exposed via HTTP |
| `management.endpoint.health.show-details` | String | `always` | Health detail visibility (`never`, `when-authorized`, `always`) |
| `management.endpoint.health.show-components` | String | `always` | Show individual health components |
| `management.health.db.enabled` | Boolean | `true` | Include database health check |
| `management.health.redis.enabled` | Boolean | `true` | Include Redis health check |
| `management.endpoint.health.probes.enabled` | Boolean | `true` | Enable Kubernetes liveness/readiness probes |
| `management.health.livenessState.enabled` | Boolean | `true` | Enable liveness state indicator |
| `management.health.readinessState.enabled` | Boolean | `true` | Enable readiness state indicator |
| `management.metrics.enable.cache` | Boolean | `true` | Enable cache metrics collection |

**Exposed endpoints**:
- `/actuator/health` — Health status (includes db, redis, disk checks)
- `/actuator/health/liveness` — Kubernetes liveness probe
- `/actuator/health/readiness` — Kubernetes readiness probe
- `/actuator/info` — Application info
- `/actuator/metrics` — Available metrics list
- `/actuator/metrics/{name}` — Specific metric value
- `/actuator/caches` — Cache statistics
- `/actuator/prometheus` — Prometheus scrape endpoint

---

### 24. Logging Configuration

```properties
logging.level.com.advansys.legal_ai_assistant=DEBUG
logging.level.org.springframework.ai=DEBUG
logging.level.org.springframework.ai.openai=DEBUG
logging.level.org.springframework.ai.chat=DEBUG
logging.level.org.springframework.web=DEBUG
logging.level.org.springframework.web.client=DEBUG
logging.level.reactor.netty=DEBUG
```

| Property | Type | Default | Valid Values | Description |
|----------|------|---------|--------------|-------------|
| `logging.level.com.advansys.legal_ai_assistant` | String | `DEBUG` | `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR` | Application log level |
| `logging.level.org.springframework.ai` | String | `DEBUG` | Same as above | Spring AI framework logs |
| `logging.level.org.springframework.ai.openai` | String | `DEBUG` | Same as above | OpenAI integration logs |
| `logging.level.org.springframework.ai.chat` | String | `DEBUG` | Same as above | Chat model interaction logs |
| `logging.level.org.springframework.web` | String | `DEBUG` | Same as above | Spring Web MVC logs |
| `logging.level.org.springframework.web.client` | String | `DEBUG` | Same as above | HTTP client logs |
| `logging.level.reactor.netty` | String | `DEBUG` | Same as above | Reactive Netty transport logs |

**Production recommendation**: Set all log levels to `INFO` or `WARN` to reduce log volume:
```properties
logging.level.com.advansys.legal_ai_assistant=INFO
logging.level.org.springframework.ai=WARN
logging.level.org.springframework.web=WARN
logging.level.reactor.netty=WARN
```

---

## Property Count Summary

| Category | Properties | Section |
|----------|-----------|---------|
| Application Identity | 1 | §1 |
| Database | 5 | §2 |
| JPA/Hibernate | 4 | §3 |
| Flyway | 1 | §4 |
| OpenAI | 3 | §5 |
| Anthropic/Claude | 2 | §6 |
| Google Gemini | 1 | §7 |
| Claude PDF Extraction | 3 | §8 |
| OpenAI PDF Extraction | 5 | §9 |
| Gemini PDF Extraction | 3 | §10 |
| Extraction Strategy | 2 | §11 |
| Session | 3 | §12 |
| Redis | 7 | §13 |
| Cache | 6 | §14 |
| JWT | 2 | §15 |
| Vector Store (pgvector) | 4 | §16 |
| Document Upload | 3 | §17 |
| RAG Chunking | 3 | §18 |
| RAG Retrieval | 2 | §19 |
| Session Documents | 4 | §20 |
| Contract Analysis | 6 | §21 |
| Memory Management | 12 | §22 |
| Actuator & Monitoring | 9 | §23 |
| Logging | 7 | §24 |
| **Total** | **97** | |

---

## Related Documentation

- [Local Setup Guide](../getting-started/local-setup.md) — Environment setup with Docker Compose
- [Minimal Setup Guide](../getting-started/minimal-setup.md) — Running without Redis or monitoring
- [Security Model](../architecture/security-model.md) — JWT and session configuration details
- [RAG Pipeline](../architecture/rag-pipeline.md) — RAG chunking and retrieval tuning
- [Caching Layer](../architecture/caching-layer.md) — Cache namespace and TTL optimization
- [PDF Extraction](../architecture/pdf-extraction.md) — Extraction strategy selection guide
- [Monitoring Overview](../monitoring/overview.md) — Actuator and Prometheus configuration
- [Custom Metrics](../monitoring/custom-metrics.md) — Application-specific metrics configuration
