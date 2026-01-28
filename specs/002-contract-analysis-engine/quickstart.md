# Quickstart: Contract Analysis Engine Development

**Feature Branch**: `002-contract-analysis-engine`
**Date**: 2026-01-27

## Prerequisites

- Java 25 (required by existing project)
- Maven 3.9+
- Docker & Docker Compose (for PostgreSQL with pgvector)
- IDE with Spring Boot support (IntelliJ IDEA recommended)

## Environment Setup

### 1. Start Database

```bash
# From repository root
docker-compose up -d postgres
```

Verify PostgreSQL is running:
```bash
docker-compose ps
# Should show legal-ai-postgres as "Up"
```

### 2. Configure API Keys

Ensure the following are set in `src/main/resources/application.properties` or environment variables:

```properties
# Required for clause extraction and risk analysis
spring.ai.openai.api-key=sk-proj-your-key

# Optional: Alternative models
spring.ai.anthropic.api-key=your-anthropic-key
spring.ai.google.genai.api-key=your-gemini-key
```

### 3. Build and Run

```bash
# Build the project
mvn clean compile

# Run tests
mvn test

# Start the application
mvn spring-boot:run
```

Application starts at: `http://localhost:8080`

## Development Workflow

### Package Structure

Create new files in this structure:

```
src/main/java/com/advansys/legal_ai_assistant/
└── analysis/                 # NEW package for this feature
    ├── engine/               # Analysis engines
    ├── model/                # Data models (records/classes)
    ├── service/              # Business logic services
    └── config/               # Configuration classes
```

### Step 1: Create Model Classes

Start with the data models in `analysis/model/`:

```java
// ClauseType.java
package com.advansys.legal_ai_assistant.analysis.model;

public enum ClauseType {
    TERMINATION("Termination", RiskCategory.BUSINESS_CONTINUITY, 15),
    LIABILITY("Liability", RiskCategory.FINANCIAL, 25),
    // ... add all 20 types
    ;

    private final String displayName;
    private final RiskCategory riskCategory;
    private final int baseRiskWeight;

    // constructor and getters
}
```

```java
// Clause.java
package com.advansys.legal_ai_assistant.analysis.model;

public record Clause(
    UUID id,
    ClauseType type,
    String text,
    int startPosition,
    int endPosition,
    Integer pageNumber,
    ConfidenceLevel confidence,
    List<Clause> subClauses
) {}
```

### Step 2: Create Analysis Engines

Each engine is a Spring `@Component`:

```java
// ClauseExtractionEngine.java
package com.advansys.legal_ai_assistant.analysis.engine;

@Component
public class ClauseExtractionEngine {

    private final ChatClient chatClient;

    public ClauseExtractionEngine(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public List<Clause> extractClauses(String contractText) {
        // Implementation using Spring AI structured output
        return chatClient.prompt()
            .user(buildPrompt(contractText))
            .call()
            .entity(new ParameterizedTypeReference<List<Clause>>() {});
    }

    private String buildPrompt(String contractText) {
        return """
            Analyze the following contract and extract all clauses.
            For each clause, identify:
            - The clause type (from the predefined taxonomy)
            - The full text of the clause
            - Your confidence level (HIGH, MEDIUM, LOW)

            Contract:
            %s
            """.formatted(contractText);
    }
}
```

### Step 3: Create Main Service

```java
// ContractAnalysisService.java
package com.advansys.legal_ai_assistant.analysis.service;

@Service
public class ContractAnalysisService {

    private final ClauseExtractionEngine clauseEngine;
    private final RiskScoringEngine riskEngine;
    private final MetadataExtractionEngine metadataEngine;
    private final InsightGenerationEngine insightEngine;
    private final SessionDocumentStore documentStore;

    public AnalysisResult analyzeContract(String sessionId, String documentId) {
        // 1. Get document from session store
        SessionDocument doc = documentStore.getDocument(sessionId, documentId)
            .orElseThrow(() -> new DocumentNotFoundException(documentId));

        String contractText = doc.getExtractedText();

        // 2. Run analysis stages (can be parallelized)
        List<Clause> clauses = clauseEngine.extractClauses(contractText);
        RiskAssessment risk = riskEngine.scoreRisks(clauses, contractText);
        ContractMetadata metadata = metadataEngine.extractMetadata(contractText);
        ContractInsight insight = insightEngine.generateInsights(clauses, risk, metadata);

        return new AnalysisResult(clauses, risk, metadata, insight);
    }
}
```

### Step 4: Create REST Controller

```java
// ContractAnalysisController.java
package com.advansys.legal_ai_assistant.controller;

@RestController
@RequestMapping("/api/contracts")
public class ContractAnalysisController {

    private final ContractAnalysisJobService jobService;

    @PostMapping("/{documentId}/analyze")
    public ResponseEntity<AnalysisJobResponse> analyzeContract(
            @PathVariable String documentId,
            @AuthenticationPrincipal UserDetails user,
            HttpSession session) {

        AnalysisJob job = jobService.submitAnalysis(
            session.getId(),
            documentId,
            user.getUsername()
        );

        return ResponseEntity.accepted()
            .body(new AnalysisJobResponse(job.getId(), job.getStatus()));
    }

    @GetMapping("/analysis/{jobId}")
    public ResponseEntity<AnalysisJobResult> getAnalysisResult(
            @PathVariable UUID jobId,
            HttpSession session) {

        AnalysisJob job = jobService.getJob(session.getId(), jobId)
            .orElseThrow(() -> new JobNotFoundException(jobId));

        return ResponseEntity.ok(toJobResult(job));
    }
}
```

## Testing

### Unit Test Example

```java
// ClauseExtractionEngineTest.java
@ExtendWith(MockitoExtension.class)
class ClauseExtractionEngineTest {

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    private ClauseExtractionEngine engine;

    @BeforeEach
    void setUp() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(chatClient);
        engine = new ClauseExtractionEngine(builder);
    }

    @Test
    void extractClauses_shouldIdentifyTerminationClause() {
        // Given
        String contract = "This agreement may be terminated by either party...";
        List<Clause> expectedClauses = List.of(
            new Clause(UUID.randomUUID(), ClauseType.TERMINATION,
                       "This agreement may be terminated...", 0, 50, 1,
                       ConfidenceLevel.HIGH, List.of())
        );

        when(chatClient.prompt()).thenReturn(mock(ChatClient.PromptSpec.class));
        // ... setup mock chain

        // When
        List<Clause> result = engine.extractClauses(contract);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).type()).isEqualTo(ClauseType.TERMINATION);
    }
}
```

### Integration Test Example

```java
// ContractAnalysisIntegrationTest.java
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ContractAnalysisIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SessionDocumentStore documentStore;

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
        DockerImageName.parse("pgvector/pgvector:pg16")
    );

    @Test
    @WithMockUser(username = "testuser")
    void analyzeContract_shouldReturnJobId() throws Exception {
        // Given
        String sessionId = "test-session";
        String documentId = setupTestDocument(sessionId);

        // When/Then
        mockMvc.perform(post("/api/contracts/{documentId}/analyze", documentId)
                .sessionAttr("SPRING_SECURITY_CONTEXT", securityContext))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").exists())
            .andExpect(jsonPath("$.status").value("PENDING"));
    }
}
```

## Configuration Properties

Add these to `application.properties`:

```properties
# Contract Analysis Configuration
contract.analysis.thread-pool-size=10
contract.analysis.job-timeout-minutes=5
contract.analysis.cleanup-interval-minutes=30

# Risk Scoring Weights (can be tuned)
contract.analysis.risk.liability-weight=25
contract.analysis.risk.indemnity-weight=25
contract.analysis.risk.termination-weight=15
```

## Debugging Tips

### Enable Debug Logging

```properties
logging.level.com.advansys.legal_ai_assistant.analysis=DEBUG
logging.level.org.springframework.ai=DEBUG
```

### Test with Sample Contract

Create a test contract file at `src/test/resources/contracts/sample-nda.txt`:

```text
NON-DISCLOSURE AGREEMENT

This Non-Disclosure Agreement ("Agreement") is entered into as of January 1, 2026
by and between Acme Corporation ("Disclosing Party") and Beta Inc. ("Receiving Party").

1. CONFIDENTIALITY
The Receiving Party agrees to hold all Confidential Information in strict confidence...

2. TERM
This Agreement shall remain in effect for a period of two (2) years from the Effective Date...

3. TERMINATION
Either party may terminate this Agreement with thirty (30) days written notice...

4. GOVERNING LAW
This Agreement shall be governed by the laws of the State of California...
```

### Use Testcontainers Locally

For faster local development with real database:

```java
@TestConfiguration
@Profile("integration-test")
public class TestDatabaseConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16")
        );
    }
}
```

## API Testing

### Using curl

```bash
# 1. Login
curl -c cookies.txt -X POST http://localhost:8080/login \
  -d "username=admin&password=admin"

# 2. Upload a contract
curl -b cookies.txt -X POST http://localhost:8080/api/session/documents/upload \
  -F "file=@sample-contract.pdf"

# 3. Start analysis
curl -b cookies.txt -X POST http://localhost:8080/api/contracts/{documentId}/analyze

# 4. Check status
curl -b cookies.txt http://localhost:8080/api/contracts/analysis/{jobId}/status

# 5. Get results
curl -b cookies.txt http://localhost:8080/api/contracts/analysis/{jobId}

# 6. List analysis jobs for session
curl -b cookies.txt http://localhost:8080/api/contracts/analysis/session

# 7. Compare two documents
curl -b cookies.txt -X POST http://localhost:8080/api/contracts/compare \
    -H "Content-Type: application/json" \
    -d '{"documentAId":"{docA}","documentBId":"{docB}"}'

# 8. Check comparison status
curl -b cookies.txt http://localhost:8080/api/contracts/comparison/{jobId}/status

# 9. Get comparison results
curl -b cookies.txt http://localhost:8080/api/contracts/comparison/{jobId}

# 10. List comparison jobs for session
curl -b cookies.txt http://localhost:8080/api/contracts/comparison/session
```

### Using HTTPie

```bash
# Login and store session
http --session=legal POST :8080/login username=admin password=admin

# Upload document
http --session=legal POST :8080/api/session/documents/upload file@contract.pdf

# Analyze
http --session=legal POST :8080/api/contracts/{documentId}/analyze

# Get results
http --session=legal :8080/api/contracts/analysis/{jobId}

# List analysis jobs
http --session=legal :8080/api/contracts/analysis/session

# Compare documents
http --session=legal POST :8080/api/contracts/compare documentAId={docA} documentBId={docB}

# Comparison status
http --session=legal :8080/api/contracts/comparison/{jobId}/status

# Comparison results
http --session=legal :8080/api/contracts/comparison/{jobId}

# List comparisons
http --session=legal :8080/api/contracts/comparison/session
```

## Next Steps

1. Run `/speckit.tasks` to generate implementation tasks
2. Implement models in `analysis/model/`
3. Implement engines in `analysis/engine/`
4. Implement services in `analysis/service/`
5. Add controller endpoints
6. Write unit and integration tests
7. Update documentation
