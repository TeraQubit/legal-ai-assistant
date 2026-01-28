# Legal AI Assistant

A sophisticated multi-agent LLM orchestration system built with Spring Boot and Spring AI, providing specialized legal assistance through domain-specific AI agents.

## Features

- **Legal Research** - Case law, statutes, regulations, and legal precedents analysis
- **Contract Analysis** - Contract review, risk assessment, and clause interpretation
- **Document Drafting** - Legal document creation and templating
- **General Legal Assistance** - Legal concept explanation and guidance
- **Multi-Agent Orchestration** - Complex query decomposition and parallel execution
- **Real-time Streaming** - SSE-based response streaming for immediate feedback
- **Persistent Chat History** - PostgreSQL-backed conversation memory

## Technology Stack

| Component | Technology |
|-----------|------------|
| Language | Java 25 |
| Framework | Spring Boot 3.5.x |
| AI Integration | Spring AI 1.1.0 |
| LLM Provider | OpenAI (GPT-4/GPT-3.5) |
| Database | PostgreSQL 17 with PGVector |
| Container | Testcontainers |
| Build Tool | Maven |
| Frontend | Thymeleaf, HTML5, CSS3, JavaScript |

## Prerequisites

- Java 25 or later
- Docker (for Testcontainers - auto-provisions PostgreSQL)
- OpenAI API key

## Quick Start

### 1. Clone the repository

```bash
git clone <repository-url>
cd legal-ai-assistant
```

### 2. Set up environment variables

```bash
export OPENAI_API_KEY=your-openai-api-key
```

### 3. Run the application

```bash
./mvnw spring-boot:run
```

The application will automatically provision a PostgreSQL database with PGVector using Testcontainers.

### 4. Access the application

Open your browser and navigate to: http://localhost:8080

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
# OpenAI API Key (required)
spring.ai.openai.api-key=${OPENAI_API_KEY}

# JPA/Hibernate
spring.jpa.hibernate.ddl-auto=update

# Vector Store (PGVector)
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536
```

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

## License

See [LICENSE](LICENSE) file for details.

## Documentation

For detailed technical architecture, see [ARCHITECTURE.md](ARCHITECTURE.md).
