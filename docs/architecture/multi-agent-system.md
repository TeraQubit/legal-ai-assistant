# Multi-Agent System Architecture

**Agent-based LLM orchestration** — 5 specialized agents with intelligent routing and orchestration.

---

## Agent Inventory

| Agent ID | Name | Purpose | Trigger Keywords | Primary LLM |
|----------|------|---------|------------------|-------------|
| `LEGAL_RESEARCH` | Legal Research Agent | Case law, statutes, regulations, legal precedents | "case law", "statute", "precedent", "regulation", "court decision" | GPT-4 |
| `CONTRACT_ANALYSIS` | Contract Analysis Agent | Contract review, risk assessment, clause interpretation | "contract", "agreement", "clause", "terms", "liability", "indemnity" | Claude Sonnet 4 |
| `DOCUMENT_DRAFTING` | Document Drafting Agent | Legal document creation, templates, formatting | "draft", "create", "write", "template", "document" | GPT-4 |
| `GENERAL_LEGAL` | General Legal Agent | Legal concepts, definitions, general guidance | "explain", "what is", "how does", "define" | GPT-4 |
| `ORCHESTRATOR` | Orchestrator Agent | Complex query decomposition, multi-agent coordination | (Complex queries requiring multiple agents) | GPT-4 |

---

## Agent Routing Workflow

```mermaid
flowchart TD
    Start([User Query]) --> Classify{Query Classification}
    
    Classify -->|Simple Query| Keywords[Keyword Analysis]
    Classify -->|Complex Query| Orchestrator[Orchestrator Agent]
    
    Keywords -->|"case law", "statute"| LegalResearch[Legal Research Agent]
    Keywords -->|"contract", "clause"| ContractAnalysis[Contract Analysis Agent]
    Keywords -->|"draft", "create"| DocumentDrafting[Document Drafting Agent]
    Keywords -->|"explain", "what is"| GeneralLegal[General Legal Agent]
    
    Orchestrator --> Decompose[Decompose into Subtasks]
    Decompose --> SubTask1[Subtask 1: Research]
    Decompose --> SubTask2[Subtask 2: Analysis]
    Decompose --> SubTask3[Subtask 3: Synthesis]
    
    SubTask1 --> LegalResearch
    SubTask2 --> ContractAnalysis
    SubTask3 --> Synthesis[Synthesize Results]
    
    LegalResearch --> Response1[Response Fragment]
    ContractAnalysis --> Response2[Response Fragment]
    DocumentDrafting --> Response3[Response Fragment]
    GeneralLegal --> Response4[Response Fragment]
    
    Response1 --> Final[Final Response]
    Response2 --> Final
    Response3 --> Final
    Response4 --> Final
    Synthesis --> Final
    
    Final --> End([Stream to User])
```

---

## Query Classification Logic

### Simple Query Detection

A query is **simple** if:
- Contains clear domain keywords (e.g., "contract review", "case law search")
- Single intent (one primary action verb)
- No multi-step requirements
- Can be handled by a single agent

**Example**: "What is force majeure in a contract?"
- **Agent**: Contract Analysis Agent
- **Rationale**: Single keyword ("contract"), single concept ("force majeure")

### Complex Query Detection

A query is **complex** if:
- Multiple domains (e.g., research case law + draft contract)
- Multi-step workflow (e.g., analyze → compare → recommend)
- Conditional logic (e.g., "if X, then Y")
- Requires synthesis from multiple sources

**Example**: "Review this NDA, compare it to industry standards, and suggest improvements"
- **Agent**: Orchestrator Agent
- **Rationale**: 3 steps (review, compare, suggest), multiple agents needed

---

## Routing Implementation

### RoutingWorkflow.java

```java
public AgentType determineAgentFromQuery(String userMessage) {
    String lowerMessage = userMessage.toLowerCase();
    
    // Legal Research triggers
    if (containsAny(lowerMessage, 
        "case law", "statute", "regulation", "precedent", 
        "court decision", "legal research", "jurisprudence")) {
        return AgentType.LEGAL_RESEARCH;
    }
    
    // Contract Analysis triggers
    if (containsAny(lowerMessage, 
        "contract", "agreement", "clause", "terms and conditions",
        "liability", "indemnity", "breach", "warranty")) {
        return AgentType.CONTRACT_ANALYSIS;
    }
    
    // Document Drafting triggers
    if (containsAny(lowerMessage, 
        "draft", "create document", "write", "template",
        "generate", "prepare document")) {
        return AgentType.DOCUMENT_DRAFTING;
    }
    
    // Complex query detection → Orchestrator
    if (isComplexQuery(lowerMessage)) {
        return AgentType.ORCHESTRATOR;
    }
    
    // Default: General Legal
    return AgentType.GENERAL_LEGAL;
}
```

### Complex Query Heuristics

```java
private boolean isComplexQuery(String message) {
    // Multi-step indicators
    if (containsMultipleSteps(message)) return true;
    
    // Multiple agent domains
    int domainCount = countDomains(message);
    if (domainCount >= 2) return true;
    
    // Conditional logic
    if (message.contains("if") && message.contains("then")) return true;
    
    // Comparative analysis
    if (containsAny(message, "compare", "versus", "difference between")) {
        return true;
    }
    
    return false;
}
```

---

## Orchestration Patterns

### Pattern 1: Single Agent Execution

**Use Case**: Simple, domain-specific queries

```
User Query → RoutingWorkflow → Select Agent → Execute → Stream Response
```

**Example Flow**:
1. Query: "What are liquidated damages clauses?"
2. Route to: Contract Analysis Agent
3. Execute: Single LLM call with contract expertise prompt
4. Return: Streaming response

**Latency**: 2-5 seconds (single LLM call)

---

### Pattern 2: Orchestrated Multi-Agent Workflow

**Use Case**: Complex queries requiring multiple agents

```
User Query → Orchestrator → Decompose → Execute Agents (Parallel/Sequential) → Synthesize → Stream Response
```

**Example Flow**:
1. Query: "Review this employment contract, identify potential legal risks based on California labor law, and suggest revisions"
2. Orchestrator decomposes into:
   - **Subtask 1**: Contract Analysis Agent → Review contract structure
   - **Subtask 2**: Legal Research Agent → Lookup California labor law requirements
   - **Subtask 3**: Orchestrator → Synthesize findings + suggest revisions
3. Execute subtasks (parallel where possible)
4. Synthesize results
5. Stream unified response

**Latency**: 5-15 seconds (multiple LLM calls + synthesis)

---

### Pattern 3: Iterative Refinement

**Use Case**: User follows up with clarifications

```
Initial Query → Agent Response → Follow-up Query → Same Agent (with context) → Refined Response
```

**Context Management**:
- Spring AI `ChatMemory` maintains conversation history
- PostgreSQL stores session messages
- Redis caches recent exchanges (TTL 1 hour)

**Example Flow**:
1. Query: "Explain non-compete clauses"
2. Agent: General Legal Agent responds
3. Follow-up: "Are they enforceable in California?"
4. Agent: Legal Research Agent (route change based on jurisdiction keyword)
5. Context: Previous message included in prompt ("User previously asked about non-compete clauses...")

---

## Agent Implementation Structure

### Base Agent Class

```java
public abstract class BaseAgent {
    protected final ChatClient chatClient;
    protected final ChatMemory chatMemory;
    
    public abstract AgentType getAgentType();
    
    public String executeTask(String userMessage, String sessionId) {
        // 1. Load context from memory
        List<Message> history = chatMemory.getMessages(sessionId);
        
        // 2. Build prompt with agent-specific system message
        String systemPrompt = getSystemPrompt();
        
        // 3. Execute LLM call
        ChatResponse response = chatClient.prompt()
            .system(systemPrompt)
            .user(userMessage)
            .messages(history)
            .call()
            .chatResponse();
        
        // 4. Store in memory
        chatMemory.add(sessionId, userMessage, response.getResult());
        
        return response.getResult().getOutput().getContent();
    }
    
    protected abstract String getSystemPrompt();
}
```

### Example: Legal Research Agent

```java
@Component
public class LegalResearchAgent extends BaseAgent {
    
    @Override
    public AgentType getAgentType() {
        return AgentType.LEGAL_RESEARCH;
    }
    
    @Override
    protected String getSystemPrompt() {
        return """
            You are a legal research specialist with expertise in:
            - Case law analysis and citation (Bluebook format)
            - Statutory interpretation
            - Regulatory compliance research
            - Legal precedent identification
            
            When answering:
            1. Cite relevant cases with full citations
            2. Explain the legal reasoning
            3. Identify potential jurisdictional differences
            4. Provide recent case law where applicable
            
            Be precise, cite sources, and indicate confidence level.
            """;
    }
}
```

---

## Adding a New Agent

**Step-by-step guide** to extend the system with a new agent:

### 1. Define Agent Type

Edit `AgentType.java`:
```java
public enum AgentType {
    LEGAL_RESEARCH("Legal Research Agent"),
    CONTRACT_ANALYSIS("Contract Analysis Agent"),
    DOCUMENT_DRAFTING("Document Drafting Agent"),
    GENERAL_LEGAL("General Legal Agent"),
    ORCHESTRATOR("Orchestrator Agent"),
    IP_SPECIALIST("Intellectual Property Agent");  // NEW
}
```

### 2. Create Agent Class

Create `IpSpecialistAgent.java`:
```java
@Component
public class IpSpecialistAgent extends BaseAgent {
    
    @Override
    public AgentType getAgentType() {
        return AgentType.IP_SPECIALIST;
    }
    
    @Override
    protected String getSystemPrompt() {
        return """
            You are an intellectual property law specialist...
            [agent-specific prompt]
            """;
    }
}
```

### 3. Update Routing Logic

Edit `RoutingWorkflow.java`:
```java
// Add IP-specific triggers
if (containsAny(lowerMessage, 
    "patent", "trademark", "copyright", "trade secret", 
    "intellectual property", "ip infringement")) {
    return AgentType.IP_SPECIALIST;
}
```

### 4. Register in Agent Factory

Edit `AgentFactory.java`:
```java
@Component
public class AgentFactory {
    private final Map<AgentType, BaseAgent> agents;
    
    public AgentFactory(LegalResearchAgent legalResearch,
                       ContractAnalysisAgent contractAnalysis,
                       IpSpecialistAgent ipSpecialist) {  // NEW
        agents = Map.of(
            AgentType.LEGAL_RESEARCH, legalResearch,
            AgentType.CONTRACT_ANALYSIS, contractAnalysis,
            AgentType.IP_SPECIALIST, ipSpecialist  // NEW
        );
    }
}
```

### 5. Add Tests

Create `IpSpecialistAgentTest.java`:
```java
@SpringBootTest
class IpSpecialistAgentTest {
    @Test
    void shouldHandlePatentQuery() {
        String query = "What is the patent application process?";
        // Test routing and response
    }
}
```

**That's it!** The new agent is integrated. No changes needed to controllers, caching layer, or monitoring.

---

## Agent Performance Metrics

See [Custom Metrics Reference](../monitoring/custom-metrics.md) for detailed metrics.

| Metric | Type | Labels | Purpose |
|--------|------|--------|---------|
| `llm_calls_total` | Counter | `agent_type`, `model`, `cached` | Count calls per agent |
| `llm_call_duration_seconds` | Timer | `agent_type`, `model` | Agent response latency |
| `llm_tokens_total` | Counter | `agent_type`, `type=[input|output]` | Token usage per agent |
| `llm_errors_total` | Counter | `agent_type`, `error_type` | Agent error rates |

**Query Example** (Prometheus):
```promql
# Agent usage distribution
sum by (agent_type) (llm_calls_total)

# Average latency by agent
avg by (agent_type) (llm_call_duration_seconds)
```

---

## Related Documentation

- [System Overview](./overview.md) — High-level architecture
- [RAG Pipeline](./rag-pipeline.md) — Document context retrieval for agents
- [Caching Layer](./caching-layer.md) — Agent response caching
- [Custom Metrics](../monitoring/custom-metrics.md) — Agent performance metrics
