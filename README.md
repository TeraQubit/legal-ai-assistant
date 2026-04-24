# Legal AI Assistant

A sophisticated multi-agent LLM orchestration system built with Spring Boot and Spring AI, providing specialized legal assistance through domain-specific AI agents.

## 📚 Documentation

**Complete documentation is available in the [docs/](./docs/) directory:**

- **[Getting Started](./docs/getting-started/local-setup.md)** — Full setup guide with prerequisites, Docker Compose, and verification
- **[Architecture](./docs/architecture/overview.md)** — System design, multi-agent orchestration, RAG pipeline, caching, security
- **[API Reference](./docs/api/reference.md)** — All 35 endpoints with curl examples
- **[Configuration](./docs/configuration/reference.md)** — Complete property reference (80+ settings)
- **[Monitoring](./docs/monitoring/overview.md)** — Prometheus, Grafana, Loki setup and queries
- **[Troubleshooting](./docs/troubleshooting.md)** — Solutions to 17+ common issues

**Quick Links**: [Prerequisites](./docs/getting-started/prerequisites.md) | [Minimal Setup](./docs/getting-started/minimal-setup.md) | [Authentication](./docs/api/authentication.md) | [Custom Metrics](./docs/monitoring/custom-metrics.md)

---

## Features

### Legal Intelligence
- **Legal Research** - Case law, statutes, regulations, and legal precedents analysis
- **Contract Analysis** - Contract review, risk assessment, and clause interpretation
- **Document Drafting** - Legal document creation and templating
- **General Legal Assistance** - Legal concept explanation and guidance
- **Multi-Agent Orchestration** - Complex query decomposition and parallel execution
- **Real-time Streaming** - SSE-based response streaming for immediate feedback
- **Persistent Chat History** - PostgreSQL-backed conversation memory

### Enterprise Security
- **JWT Authentication** - Stateless token-based API authentication with 1-hour expiry
- **BCrypt Password Hashing** - Industry-standard password encryption
- **Automatic Password Migration** - Transparent migration from legacy plaintext passwords
- **Login Rate Limiting** - Protection against brute-force attacks (5 attempts, 15-min lockout)
- **Health Monitoring** - Actuator endpoints for deployment automation
- **Structured Logging** - JSON-formatted logs with correlation IDs

## Technology Stack

| Component | Technology |
|-----------|------------|
| Language | Java 25 |
| Framework | Spring Boot 3.5.x |
| AI Integration | Spring AI 1.1.0 |
| LLM Provider | OpenAI (GPT-4/GPT-3.5) |
| Database | PostgreSQL 16 with pgvector |
| Security | Spring Security, JWT (JJWT 0.12.5), BCrypt |
| Containerization | Docker, Docker Compose |
| CI/CD | GitHub Actions |
| Build Tool | Maven |
| Frontend | Thymeleaf, HTML5, CSS3, JavaScript |

## Prerequisites

- Java 25 or later
- Docker and Docker Compose (for development and production)
- OpenAI API key
- PostgreSQL 16+ with pgvector extension (for production)
- Redis 7+ (for caching and session persistence)

## Redis Caching & Sessions

The application uses Redis for distributed caching and session persistence. When running with Docker Compose,
Redis is included automatically. For local development or production, configure the following environment variables:

| Variable | Description | Default |
|----------|-------------|---------|
| `REDIS_HOST` | Redis hostname | localhost |
| `REDIS_PORT` | Redis port | 6379 |
| `REDIS_PASSWORD` | Redis password (optional) | (empty) |
| `REDIS_DATABASE` | Redis database index | 0 |
| `REDIS_TIMEOUT` | Connection timeout (ms) | 2000 |
| `REDIS_MAX_CONNECTIONS` | Lettuce pool max connections | 10 |
| `REDIS_SSL_ENABLED` | Enable TLS/SSL | false |
| `SESSION_NAMESPACE` | Session key namespace | legal-ai:local:session |
| `CACHE_ENV` | Cache namespace environment | local |

## Quick Start

### Option 1: Docker Compose (Recommended)

```bash
# Clone the repository
git clone <repository-url>
cd legal-ai-assistant

# Set environment variables (create .env file)
cat > .env << EOF
JWT_SECRET=your-256-bit-secret-key-min-32-chars
OPENAI_API_KEY=your-openai-api-key
REDIS_HOST=redis
REDIS_PORT=6379
EOF

# Start the application
docker-compose up -d

# View logs
docker-compose logs -f app
```

### Option 2: Local Development

```bash
# Clone the repository
git clone <repository-url>
cd legal-ai-assistant

# Set up environment variables
export OPENAI_API_KEY=your-openai-api-key
export JWT_SECRET=dev-secret-key-min-32-characters

# Start PostgreSQL (via Docker Compose)
docker-compose up -d postgres

# Run the application
./mvnw spring-boot:run
```

### Access the Application

Open your browser and navigate to: http://localhost:8080

**Default credentials**: Set up users via database or use the authentication API.

## Monitoring & Observability

Docker Compose includes a full monitoring stack (Prometheus, Grafana, Loki, Promtail).

**Access URLs**:
- Grafana: http://localhost:3000 (admin / ${GRAFANA_ADMIN_PASSWORD:-admin})
- Prometheus: http://localhost:9090
- Loki: http://localhost:3100 (internal)

**Dashboards**:
- Operations: Cache Overview, System Overview, Log Overview
- Data Science: Application Overview, LLM Metrics

## Project Structure

```
src/main/java/com/advansys/legal_ai_assistant/
├── LegalAiAssistantApplication.java    # Application entry point
├── config/                              # Configuration classes
├── controller/                          # REST API endpoints
│   └── ChatController.java              # SSE streaming & routing
├── service/                             # Business logic
│   ├── AgentOrchestratorService.java    # Main orchestration
│   ├── AiChatService.java               # OpenAI integration
│   └── PostgresChatMemory.java          # Chat history persistence
├── agent/                               # Agent system
│   ├── LegalAgent.java                  # Agent interface
│   ├── AbstractLegalAgent.java          # Base implementation
│   ├── AgentType.java                   # Agent type enum
│   └── impl/                            # Specialized agents
│       ├── LegalResearchAgent.java
│       ├── ContractAnalysisAgent.java
│       ├── DocumentDraftingAgent.java
│       └── GeneralLegalAgent.java
├── workflow/                            # Workflow orchestration
│   ├── RoutingWorkflow.java             # Query routing
│   └── OrchestratorWorkersWorkflow.java # Multi-agent coordination
├── model/                               # JPA entities
├── repository/                          # Data access layer
└── dto/                                 # Data transfer objects
```

## Authentication

The application supports both session-based and token-based authentication:

### Session-Based Authentication

Traditional form login for web interface access:

```bash
# Login via web form
curl -X POST http://localhost:8080/login \
  -d "username=yourusername&password=yourpassword" \
  -c cookies.txt

# Subsequent requests use the session cookie
curl -b cookies.txt http://localhost:8080/api/chat/stream
```

### JWT Token Authentication

Stateless API authentication for programmatic access:

```bash
# Obtain JWT token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"yourusername","password":"yourpassword"}' \
  | jq -r '.accessToken')

# Use token for API requests
curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/api/auth/me
```

**Token Properties:**
- Expiry: 1 hour (configurable via `JWT_EXPIRATION_MS`)
- Algorithm: HS256
- Stateless validation

### Security Features

- **Password Security**: All passwords stored as BCrypt hashes
- **Rate Limiting**: 5 failed login attempts trigger 15-minute account lockout
- **Password Migration**: Legacy plaintext passwords automatically migrated on first login
- **CORS Protection**: Configured for same-origin requests

### Authentication Endpoints

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| POST | `/api/auth/token` | Obtain JWT token | No |
| GET | `/api/auth/status` | Check authentication status | Optional |
| GET | `/api/auth/me` | Get current user info | Yes |
| GET | `/actuator/health` | Health check endpoint | No |

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/` | Chat web interface |
| POST | `/api/chat/stream` | Stream chat responses (SSE) |
| POST | `/api/chat/route` | Detect appropriate agent for query |

### Contract Analysis API

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/contracts/{documentId}/analyze` | Start contract analysis job |
| GET | `/api/contracts/analysis/{jobId}` | Retrieve analysis results |
| GET | `/api/contracts/analysis/{jobId}/status` | Poll analysis status |
| GET | `/api/contracts/analysis/session` | List analysis jobs for session |
| POST | `/api/contracts/compare` | Start contract comparison job |
| GET | `/api/contracts/comparison/{jobId}` | Retrieve comparison results |
| GET | `/api/contracts/comparison/{jobId}/status` | Poll comparison status |
| GET | `/api/contracts/comparison/session` | List comparison jobs for session |

### Bilingual Document Analysis API

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/session/documents/{id}/summary?outputLanguage=EN\|AR` | Generate bilingual document summary |
| POST | `/api/session/documents/{id}/risks?outputLanguage=EN\|AR` | Generate bilingual risk report |
| PATCH | `/api/session/documents/{id}/classification` | Override document type classification |

All bilingual endpoints accept an `outputLanguage` query parameter (`EN` or `AR`, default `EN`). The chat streaming endpoint also accepts `outputLanguage` in the request body to get bilingual Q&A responses.

The **Language Toggle** in the chat UI switches between English and Arabic output. The toggle persists across sessions via `localStorage`.

### Example: Stream Chat Request

```bash
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Accept: text/event-stream" \
  -d '{"message": "What are the key elements of a valid contract?", "sessionId": "my-session-123"}'
```

### Example: Get Route

```bash
curl -X POST http://localhost:8080/api/chat/route \
  -H "Content-Type: application/json" \
  -d '{"message": "Review this NDA for potential risks", "sessionId": "my-session-123"}'
```

## Agent Types

| Agent | Description | Example Queries |
|-------|-------------|-----------------|
| **Legal Research** | Case law, statutes, regulations | "Find precedents for breach of contract" |
| **Contract Analysis** | Contract review, risk assessment | "Analyze this NDA for potential risks" |
| **Document Drafting** | Legal document creation | "Draft a termination notice" |
| **General Legal** | Legal concepts, guidance | "What is the difference between civil and criminal law?" |

## Architecture

The system uses a multi-agent orchestration pattern:

1. **Routing Workflow** - Classifies incoming queries and routes to appropriate agents
2. **Single-Agent Processing** - Simple queries handled by one specialized agent
3. **Multi-Agent Orchestration** - Complex queries decomposed and processed by multiple agents in parallel, then synthesized

```
Client Request
      │
      ▼
┌─────────────────┐
│ ChatController  │
└────────┬────────┘
         │
         ▼
┌─────────────────────────┐
│ AgentOrchestratorService│
└────────┬────────────────┘
         │
    ┌────┴────┐
    ▼         ▼
Simple     Complex
Query      Query
    │         │
    ▼         ▼
┌────────┐  ┌──────────────────────┐
│ Single │  │ OrchestratorWorkers  │
│ Agent  │  │ (Parallel Execution) │
└────────┘  └──────────────────────┘
```

## Configuration

Key configuration options in `application.properties`:

```properties
# Security & Authentication
jwt.secret=${JWT_SECRET}                      # Required: min 256-bit key
jwt.expiration-ms=3600000                      # Optional: 1 hour default

# OpenAI API Key (required)
spring.ai.openai.api-key=${OPENAI_API_KEY}

# Database
spring.datasource.url=${SPRING_DATASOURCE_URL}
spring.datasource.username=${SPRING_DATASOURCE_USERNAME}
spring.datasource.password=${SPRING_DATASOURCE_PASSWORD}

# JPA/Hibernate
spring.jpa.hibernate.ddl-auto=update

# Vector Store (PGVector)
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536

# Health & Monitoring
management.endpoints.web.exposure.include=health,info
management.endpoint.health.show-details=when_authorized
```

### Environment Variables

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `JWT_SECRET` | Yes | - | JWT signing key (min 32 characters) |
| `JWT_EXPIRATION_MS` | No | 3600000 | Token expiry in milliseconds |
| `OPENAI_API_KEY` | Yes | - | OpenAI API key for LLM access |
| `SPRING_DATASOURCE_URL` | Yes | - | PostgreSQL connection URL |
| `SPRING_DATASOURCE_USERNAME` | Yes | - | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Yes | - | Database password |

## Extending the System

### Adding a New Agent

1. Add a new value to `AgentType` enum
2. Create a new class extending `AbstractLegalAgent`
3. Implement `getAgentType()` and `getSystemPrompt()`

```java
@Component
public class TaxLawAgent extends AbstractLegalAgent {

    private static final String SYSTEM_PROMPT = """
        You are a specialized tax law agent...
        """;

    public TaxLawAgent(ChatModel chatModel) {
        super(chatModel);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.TAX_LAW;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }
}
```

## Development

### Build the project

```bash
./mvnw clean package
```

### Run tests

```bash
./mvnw test
```

### Run with debug logging

```bash
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Dlogging.level.com.advansys=DEBUG"
```

## Deployment

### Docker

Build and run the application using Docker:

```bash
# Build Docker image
./build-docker.sh

# Or manually
docker build -t legal-ai-assistant:latest .

# Run with environment variables
docker run -p 8080:8080 \
  -e JWT_SECRET=your-secret-key \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host:5432/legal_ai \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=password \
  -e OPENAI_API_KEY=your-openai-key \
  legal-ai-assistant:latest
```

### Production Deployment

For production deployment guidelines, see [DEPLOYMENT.md](DEPLOYMENT.md).

**Key considerations:**
- Use strong `JWT_SECRET` (min 256 bits / 32+ characters)
- Enable HTTPS/TLS in production
- Use managed PostgreSQL with automated backups
- Configure proper CORS policies
- Enable structured logging and monitoring
- Set up health check endpoints for load balancers

### CI/CD

GitHub Actions workflow automatically:
- Runs tests on every push
- Builds Docker images on main branch
- Pushes to GitHub Container Registry (ghcr.io)

## License

See [LICENSE](LICENSE) file for details.

## Documentation

- [DEPLOYMENT.md](DEPLOYMENT.md) - Production deployment guide
- [ARCHITECTURE.md](ARCHITECTURE.md) - Technical architecture (if available)
- [specs/003-enterprise-infrastructure/](specs/003-enterprise-infrastructure/) - Infrastructure feature specs
