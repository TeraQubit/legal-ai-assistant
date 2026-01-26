# Legal AI Assistant - Technical Architecture Documentation

## Table of Contents

1. [System Overview](#1-system-overview)
2. [High-Level Architecture](#2-high-level-architecture)
3. [Component Architecture](#3-component-architecture)
4. [Class Diagrams](#4-class-diagrams)
5. [Sequence Diagrams](#5-sequence-diagrams)
6. [Data Flow](#6-data-flow)
7. [Package Structure](#7-package-structure)
8. [Core Components](#8-core-components)
9. [Agent System](#9-agent-system)
10. [Workflow Orchestration](#10-workflow-orchestration)
11. [Data Persistence Layer](#11-data-persistence-layer)
12. [Session Document Upload System](#12-session-document-upload-system)
13. [API Reference](#13-api-reference)
14. [Configuration](#14-configuration)
15. [Technology Stack](#15-technology-stack)

---

## 1. System Overview

The Legal AI Assistant is a sophisticated **multi-agent LLM orchestration system** built on Spring Boot with OpenAI integration. It provides specialized legal assistance through domain-specific AI agents that can work independently or collaborate on complex tasks.

### Key Capabilities

- **Legal Research**: Case law, statutes, regulations, and legal precedents
- **Contract Analysis**: Contract review, risk assessment, and clause interpretation
- **Document Drafting**: Legal document creation and templating
- **General Legal Assistance**: Legal concept explanation and guidance
- **Multi-Agent Orchestration**: Complex query decomposition and parallel execution

### Design Principles

- **Separation of Concerns**: Clear boundaries between presentation, service, and data layers
- **Single Responsibility**: Each agent handles a specific legal domain
- **Open/Closed Principle**: Easy to add new agents without modifying existing code
- **Dependency Injection**: Loose coupling via Spring IoC container

---

## 2. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              PRESENTATION LAYER                              │
│  ┌─────────────────┐    ┌──────────────────┐    ┌────────────────────────┐  │
│  │   chat.html     │    │    chat.js       │    │      chat.css          │  │
│  │   (Thymeleaf)   │◄──►│   (Frontend)     │    │     (Styling)          │  │
│  └─────────────────┘    └────────┬─────────┘    └────────────────────────┘  │
│                                  │ SSE/REST                                  │
└──────────────────────────────────┼──────────────────────────────────────────┘
                                   │
┌──────────────────────────────────┼──────────────────────────────────────────┐
│                              API LAYER                                       │
│                    ┌─────────────▼─────────────┐                            │
│                    │      ChatController       │                            │
│                    │  /api/chat/stream (SSE)   │                            │
│                    │  /api/chat/route  (JSON)  │                            │
│                    └─────────────┬─────────────┘                            │
└──────────────────────────────────┼──────────────────────────────────────────┘
                                   │
┌──────────────────────────────────┼──────────────────────────────────────────┐
│                           ORCHESTRATION LAYER                                │
│                    ┌─────────────▼─────────────┐                            │
│                    │ AgentOrchestratorService  │                            │
│                    │   - Route queries         │                            │
│                    │   - Manage workflows      │                            │
│                    │   - Handle streaming      │                            │
│                    └──────┬──────────┬─────────┘                            │
│                           │          │                                       │
│            ┌──────────────▼──┐   ┌───▼────────────────────┐                 │
│            │RoutingWorkflow  │   │OrchestratorWorkersFlow │                 │
│            │ (Query Routing) │   │  (Multi-Agent Tasks)   │                 │
│            └─────────────────┘   └────────────────────────┘                 │
└──────────────────────────────────┼──────────────────────────────────────────┘
                                   │
┌──────────────────────────────────┼──────────────────────────────────────────┐
│                             AGENT LAYER                                      │
│  ┌───────────────┐  ┌───────────────┐  ┌───────────────┐  ┌──────────────┐  │
│  │LegalResearch  │  │Contract       │  │Document       │  │GeneralLegal  │  │
│  │Agent          │  │AnalysisAgent  │  │DraftingAgent  │  │Agent         │  │
│  └───────┬───────┘  └───────┬───────┘  └───────┬───────┘  └──────┬───────┘  │
│          └──────────────────┼──────────────────┼─────────────────┘          │
│                    ┌────────▼────────┐                                       │
│                    │AbstractLegalAgent│                                      │
│                    │ (Base Class)     │                                      │
│                    └────────┬─────────┘                                      │
│                             │                                                │
│                    ┌────────▼─────────┐                                      │
│                    │   LegalAgent     │                                      │
│                    │   (Interface)    │                                      │
│                    └──────────────────┘                                      │
└──────────────────────────────────┼──────────────────────────────────────────┘
                                   │
┌──────────────────────────────────┼──────────────────────────────────────────┐
│                          INTEGRATION LAYER                                   │
│                    ┌─────────────▼─────────────┐                            │
│                    │    Spring AI ChatModel    │                            │
│                    │     (OpenAI Client)       │                            │
│                    └─────────────┬─────────────┘                            │
│                                  │                                           │
│                    ┌─────────────▼─────────────┐                            │
│                    │      OpenAI API           │                            │
│                    │   (GPT-4 / GPT-3.5)       │                            │
│                    └───────────────────────────┘                            │
└─────────────────────────────────────────────────────────────────────────────┘
                                   │
┌──────────────────────────────────┼──────────────────────────────────────────┐
│                          PERSISTENCE LAYER                                   │
│  ┌───────────────────┐    ┌─────▼─────────────┐    ┌─────────────────────┐  │
│  │PostgresChatMemory │◄──►│ChatMessageRepo    │◄──►│ PostgreSQL+PGVector │  │
│  │ (Chat History)    │    │  (JPA Repository) │    │    (Database)       │  │
│  └───────────────────┘    └───────────────────┘    └─────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Component Architecture

### 3.1 Layer Responsibilities

| Layer | Responsibility | Components |
|-------|----------------|------------|
| **Presentation** | User interface, SSE streaming | chat.html, chat.js, chat.css |
| **Security** | Authentication, session management | Spring Security, SecurityConfig, AuthController |
| **API** | REST endpoints, request handling | ChatController |
| **Orchestration** | Query routing, workflow management | AgentOrchestratorService, Workflows |
| **Agent** | Domain-specific LLM processing | 4 specialized agents |
| **Integration** | External API communication | Spring AI, ChatModel |
| **Persistence** | Data storage, chat history | PostgresChatMemory, JPA |

### 3.2 Component Interaction

```
┌────────────────────────────────────────────────────────────────────────┐
│                        Component Dependencies                           │
├────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│   ChatController                                                        │
│        │                                                                │
│        └──► AgentOrchestratorService                                    │
│                    │                                                    │
│                    ├──► RoutingWorkflow ──────────► ChatModel           │
│                    │                                                    │
│                    ├──► OrchestratorWorkersWorkflow ──► ChatModel       │
│                    │           │                                        │
│                    │           └──► List<LegalAgent>                    │
│                    │                      │                             │
│                    │                      └──► ChatModel                │
│                    │                                                    │
│                    ├──► List<LegalAgent>                                │
│                    │                                                    │
│                    └──► ChatMemory (PostgresChatMemory)                 │
│                               │                                         │
│                               └──► ChatMessageRepository                │
│                                          │                              │
│                                          └──► PostgreSQL                │
│                                                                         │
└────────────────────────────────────────────────────────────────────────┘
```

---

## 4. Class Diagrams

### 4.1 Agent Hierarchy (UML Class Diagram)

```
┌─────────────────────────────────────────────────────────────────┐
│                        <<interface>>                             │
│                         LegalAgent                               │
├─────────────────────────────────────────────────────────────────┤
│ + getAgentType(): AgentType                                      │
│ + getSystemPrompt(): String                                      │
│ + process(userInput: String, history: List<Message>):            │
│                                              AgentResponse       │
│ + processStream(userInput: String, history: List<Message>):      │
│                                              Flux<String>        │
└───────────────────────────────┬─────────────────────────────────┘
                                │
                                │ implements
                                ▼
┌─────────────────────────────────────────────────────────────────┐
│                     <<abstract>>                                 │
│                   AbstractLegalAgent                             │
├─────────────────────────────────────────────────────────────────┤
│ # chatModel: ChatModel                                           │
├─────────────────────────────────────────────────────────────────┤
│ + process(userInput, history): AgentResponse                     │
│ + processStream(userInput, history): Flux<String>                │
│ # buildMessages(userInput, history): List<Message>               │
│ # abstract getAgentType(): AgentType                             │
│ # abstract getSystemPrompt(): String                             │
└───────────────────────────────┬─────────────────────────────────┘
                                │
           ┌────────────────────┼────────────────────┐
           │                    │                    │
           ▼                    ▼                    ▼
┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
│LegalResearchAgent│  │ContractAnalysis  │  │DocumentDrafting  │
│                  │  │Agent             │  │Agent             │
├──────────────────┤  ├──────────────────┤  ├──────────────────┤
│-SYSTEM_PROMPT    │  │-SYSTEM_PROMPT    │  │-SYSTEM_PROMPT    │
├──────────────────┤  ├──────────────────┤  ├──────────────────┤
│+getAgentType()   │  │+getAgentType()   │  │+getAgentType()   │
│+getSystemPrompt()│  │+getSystemPrompt()│  │+getSystemPrompt()│
└──────────────────┘  └──────────────────┘  └──────────────────┘

┌──────────────────┐
│GeneralLegalAgent │
├──────────────────┤
│-SYSTEM_PROMPT    │
├──────────────────┤
│+getAgentType()   │
│+getSystemPrompt()│
└──────────────────┘
```

### 4.2 AgentType Enumeration

```
┌─────────────────────────────────────────────────────────────────┐
│                       <<enumeration>>                            │
│                         AgentType                                │
├─────────────────────────────────────────────────────────────────┤
│ LEGAL_RESEARCH("legal_research", "Legal Research Agent",         │
│                "Searches case law, statutes, regulations")       │
│                                                                  │
│ CONTRACT_ANALYSIS("contract_analysis", "Contract Analysis Agent",│
│                   "Reviews, analyzes contracts & agreements")    │
│                                                                  │
│ DOCUMENT_DRAFTING("document_drafting", "Document Drafting Agent",│
│                   "Drafts legal documents & correspondence")     │
│                                                                  │
│ GENERAL_LEGAL("general_legal", "General Legal Assistant",        │
│               "Handles general legal questions")                 │
│                                                                  │
│ ORCHESTRATOR("orchestrator", "Orchestrator Agent",               │
│              "Coordinates multi-agent tasks")                    │
├─────────────────────────────────────────────────────────────────┤
│ - id: String                                                     │
│ - displayName: String                                            │
│ - description: String                                            │
├─────────────────────────────────────────────────────────────────┤
│ + getId(): String                                                │
│ + getDisplayName(): String                                       │
│ + getDescription(): String                                       │
│ + fromId(id: String): AgentType                                  │
└─────────────────────────────────────────────────────────────────┘
```

### 4.3 Service Layer Classes

```
┌─────────────────────────────────────────────────────────────────┐
│                   AgentOrchestratorService                       │
├─────────────────────────────────────────────────────────────────┤
│ - routingWorkflow: RoutingWorkflow                               │
│ - orchestratorWorkersWorkflow: OrchestratorWorkersWorkflow       │
│ - agents: Map<AgentType, LegalAgent>                             │
│ - chatMemory: ChatMemory                                         │
├─────────────────────────────────────────────────────────────────┤
│ + processRequest(request: ChatRequest): AgentResponse            │
│ + streamRequest(request: ChatRequest): Flux<String>              │
│ + getRouteForQuery(query: String): AgentType                     │
│ + isComplexQuery(query: String): boolean                         │
│ + clearSession(sessionId: String): void                          │
│ - getAgent(type: AgentType): LegalAgent                          │
│ - saveMessage(sessionId, type, content): void                    │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                      RoutingWorkflow                             │
├─────────────────────────────────────────────────────────────────┤
│ - chatModel: ChatModel                                           │
│ - ROUTING_PROMPT: String                                         │
├─────────────────────────────────────────────────────────────────┤
│ + route(userInput: String): AgentType                            │
│ + isComplexQuery(userInput: String): boolean                     │
│ - parseAgentType(response: String): AgentType                    │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                OrchestratorWorkersWorkflow                       │
├─────────────────────────────────────────────────────────────────┤
│ - chatModel: ChatModel                                           │
│ - agents: Map<AgentType, LegalAgent>                             │
│ - executorService: ExecutorService                               │
│ - ORCHESTRATOR_PROMPT: String                                    │
│ - SYNTHESIZER_PROMPT: String                                     │
├─────────────────────────────────────────────────────────────────┤
│ + process(userInput: String, history: List<Message>): String     │
│ - analyzeAndDecompose(userInput): OrchestratorResponse           │
│ - executeSubTasks(subTasks): List<WorkerResult>                  │
│ - synthesizeResults(userInput, results): String                  │
│ - parseOrchestratorResponse(json: String): OrchestratorResponse  │
└─────────────────────────────────────────────────────────────────┘
```

### 4.4 Data Transfer Objects (DTOs)

```
┌─────────────────────────────────────────────────────────────────┐
│                    <<record>>                                    │
│                   ChatRequest                                    │
├─────────────────────────────────────────────────────────────────┤
│ + message: String                                                │
│ + sessionId: String                                              │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    <<record>>                                    │
│                   ChatResponse                                   │
├─────────────────────────────────────────────────────────────────┤
│ + content: String                                                │
│ + agentType: String                                              │
│ + success: boolean                                               │
│ + error: String                                                  │
├─────────────────────────────────────────────────────────────────┤
│ + success(content, agentType): ChatResponse                      │
│ + error(errorMessage): ChatResponse                              │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    <<record>>                                    │
│                   AgentResponse                                  │
├─────────────────────────────────────────────────────────────────┤
│ + content: String                                                │
│ + agentType: AgentType                                           │
│ + success: boolean                                               │
│ + errorMessage: String                                           │
│ + metadata: Map<String, Object>                                  │
│ + timestamp: Instant                                             │
├─────────────────────────────────────────────────────────────────┤
│ + success(content, agentType, metadata): AgentResponse           │
│ + error(agentType, errorMessage): AgentResponse                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    <<record>>                                    │
│                OrchestratorResponse                              │
├─────────────────────────────────────────────────────────────────┤
│ + analysis: String                                               │
│ + subTasks: List<SubTask>                                        │
├─────────────────────────────────────────────────────────────────┤
│                    <<record>>                                    │
│                      SubTask                                     │
├─────────────────────────────────────────────────────────────────┤
│ + agentType: AgentType                                           │
│ + taskDescription: String                                        │
│ + priority: int                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    <<record>>                                    │
│                   WorkerResult                                   │
├─────────────────────────────────────────────────────────────────┤
│ + agentType: AgentType                                           │
│ + taskDescription: String                                        │
│ + result: String                                                 │
│ + success: boolean                                               │
│ + errorMessage: String                                           │
└─────────────────────────────────────────────────────────────────┘
```

### 4.5 Persistence Layer

```
┌─────────────────────────────────────────────────────────────────┐
│                       <<interface>>                              │
│                Spring AI ChatMemory                              │
├─────────────────────────────────────────────────────────────────┤
│ + add(sessionId: String, messages: List<Message>): void          │
│ + get(sessionId: String, maxMessages: int): List<Message>        │
│ + clear(sessionId: String): void                                 │
└───────────────────────────────┬─────────────────────────────────┘
                                │ implements
                                ▼
┌─────────────────────────────────────────────────────────────────┐
│                   PostgresChatMemory                             │
├─────────────────────────────────────────────────────────────────┤
│ - chatMessageRepository: ChatMessageRepository                   │
├─────────────────────────────────────────────────────────────────┤
│ + add(sessionId, messages): void                                 │
│ + get(sessionId, maxMessages): List<Message>                     │
│ + clear(sessionId): void                                         │
│ - toEntity(sessionId, message): ChatMessage                      │
│ - toMessage(entity): Message                                     │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                       <<entity>>                                 │
│                      ChatMessage                                 │
├─────────────────────────────────────────────────────────────────┤
│ @Id @GeneratedValue                                              │
│ - id: Long                                                       │
│ @Column(name = "session_id")                                     │
│ - sessionId: String                                              │
│ @Column(name = "message_type")                                   │
│ - messageType: String  // USER, ASSISTANT, SYSTEM                │
│ @Column(columnDefinition = "TEXT")                               │
│ - content: String                                                │
│ @Column(name = "created_at")                                     │
│ - createdAt: LocalDateTime                                       │
│ @Column(columnDefinition = "TEXT")                               │
│ - metadata: String     // JSON                                   │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                     <<interface>>                                │
│               ChatMessageRepository                              │
│            extends JpaRepository<ChatMessage, Long>              │
├─────────────────────────────────────────────────────────────────┤
│ + findBySessionIdOrderByCreatedAtAsc(sessionId): List<ChatMsg>   │
│ + deleteBySessionId(sessionId: String): void                     │
│ + countBySessionId(sessionId: String): long                      │
└─────────────────────────────────────────────────────────────────┘
```

---

## 5. Sequence Diagrams

### 5.1 Simple Query Flow (Streaming)

```
┌──────┐     ┌──────────────┐     ┌────────────────────┐     ┌───────────────┐     ┌─────────────┐     ┌────────┐
│Client│     │ChatController│     │AgentOrchestrator   │     │RoutingWorkflow│     │LegalAgent   │     │ChatModel│
└──┬───┘     └──────┬───────┘     └─────────┬──────────┘     └───────┬───────┘     └──────┬──────┘     └────┬───┘
   │                │                       │                        │                    │                 │
   │ POST /api/chat/stream                  │                        │                    │                 │
   │ {message, sessionId}                   │                        │                    │                 │
   │───────────────►│                       │                        │                    │                 │
   │                │                       │                        │                    │                 │
   │                │ streamRequest(request)│                        │                    │                 │
   │                │──────────────────────►│                        │                    │                 │
   │                │                       │                        │                    │                 │
   │                │                       │ saveUserMessage()      │                    │                 │
   │                │                       │─────────────────────────────────────────────────────────────► │
   │                │                       │                        │                    │                 │
   │                │                       │ isComplexQuery(input)  │                    │                 │
   │                │                       │───────────────────────►│                    │                 │
   │                │                       │◄───────────────────────│                    │                 │
   │                │                       │         false          │                    │                 │
   │                │                       │                        │                    │                 │
   │                │                       │ route(input)           │                    │                 │
   │                │                       │───────────────────────►│                    │                 │
   │                │                       │                        │ call LLM          │                 │
   │                │                       │                        │──────────────────────────────────────►│
   │                │                       │                        │◄─────────────────────────────────────│
   │                │                       │◄───────────────────────│                    │                 │
   │                │                       │    AgentType           │                    │                 │
   │                │                       │                        │                    │                 │
   │                │                       │ processStream(input, history)               │                 │
   │                │                       │────────────────────────────────────────────►│                 │
   │                │                       │                        │                    │                 │
   │                │                       │                        │                    │ stream(prompt)  │
   │                │                       │                        │                    │────────────────►│
   │                │                       │                        │                    │                 │
   │                │     Flux<String>      │                        │                    │  Flux<String>   │
   │ ◄──────────────│◄──────────────────────│◄───────────────────────────────────────────│◄────────────────│
   │    SSE chunks  │                       │                        │                    │                 │
   │                │                       │                        │                    │                 │
   │ data: [chunk1] │                       │                        │                    │                 │
   │◄───────────────│                       │                        │                    │                 │
   │ data: [chunk2] │                       │                        │                    │                 │
   │◄───────────────│                       │                        │                    │                 │
   │     ...        │                       │                        │                    │                 │
   │ data: [DONE]   │                       │                        │                    │                 │
   │◄───────────────│                       │                        │                    │                 │
   │                │                       │                        │                    │                 │
   │                │                       │ saveAssistantMessage() │                    │                 │
   │                │                       │─────────────────────────────────────────────────────────────► │
   │                │                       │                        │                    │                 │
```

### 5.2 Complex Query Flow (Multi-Agent Orchestration)

```
┌──────┐   ┌──────────────┐   ┌─────────────────┐   ┌──────────────────┐   ┌──────────────┐   ┌─────────┐
│Client│   │ChatController│   │AgentOrchestrator│   │OrchestratorWorker│   │MultipleAgents│   │ChatModel│
└──┬───┘   └──────┬───────┘   └────────┬────────┘   └────────┬─────────┘   └──────┬───────┘   └────┬────┘
   │              │                    │                     │                    │                │
   │ POST /stream │                    │                     │                    │                │
   │─────────────►│                    │                     │                    │                │
   │              │ processRequest()   │                     │                    │                │
   │              │───────────────────►│                     │                    │                │
   │              │                    │                     │                    │                │
   │              │                    │ isComplexQuery()    │                    │                │
   │              │                    │────────────────────────────────────────────────────────────►
   │              │                    │◄───────────────────────────────────────────────────────────│
   │              │                    │      true           │                    │                │
   │              │                    │                     │                    │                │
   │              │                    │ process(input)      │                    │                │
   │              │                    │────────────────────►│                    │                │
   │              │                    │                     │                    │                │
   │              │                    │     PHASE 1: DECOMPOSITION               │                │
   │              │                    │                     │                    │                │
   │              │                    │                     │ analyzeAndDecompose()               │
   │              │                    │                     │───────────────────────────────────────►
   │              │                    │                     │◄──────────────────────────────────────│
   │              │                    │                     │ OrchestratorResponse                │
   │              │                    │                     │ {analysis, subTasks[]}              │
   │              │                    │                     │                    │                │
   │              │                    │     PHASE 2: PARALLEL EXECUTION          │                │
   │              │                    │                     │                    │                │
   │              │                    │                     │ executeSubTasks()  │                │
   │              │                    │                     │───────────────────►│                │
   │              │                    │                     │                    │                │
   │              │                    │                     │  ┌─ Agent1.process()────────────────►│
   │              │                    │                     │  │                 │◄────────────────│
   │              │                    │                     │  │                 │                │
   │              │                    │                     │  ├─ Agent2.process()────────────────►│
   │              │                    │                     │  │                 │◄────────────────│
   │              │                    │                     │  │  (parallel)     │                │
   │              │                    │                     │  └─ Agent3.process()────────────────►│
   │              │                    │                     │                    │◄────────────────│
   │              │                    │                     │                    │                │
   │              │                    │                     │◄───────────────────│                │
   │              │                    │                     │ List<WorkerResult> │                │
   │              │                    │                     │                    │                │
   │              │                    │     PHASE 3: SYNTHESIS                   │                │
   │              │                    │                     │                    │                │
   │              │                    │                     │ synthesizeResults()│                │
   │              │                    │                     │───────────────────────────────────────►
   │              │                    │                     │◄──────────────────────────────────────│
   │              │                    │                     │ Combined Response  │                │
   │              │                    │◄────────────────────│                    │                │
   │              │                    │                     │                    │                │
   │              │◄───────────────────│                     │                    │                │
   │              │   AgentResponse    │                     │                    │                │
   │◄─────────────│                    │                     │                    │                │
   │  SSE/JSON    │                    │                     │                    │                │
```

### 5.3 Routing Decision Flow

```
┌──────────────────┐     ┌───────────────────┐     ┌─────────────────────────────────────────┐
│  RoutingWorkflow │     │     ChatModel     │     │              LLM Response               │
└────────┬─────────┘     └─────────┬─────────┘     └───────────────────┬─────────────────────┘
         │                         │                                   │
         │ Build Classification    │                                   │
         │ Prompt with:            │                                   │
         │ - Agent descriptions    │                                   │
         │ - Keywords per agent    │                                   │
         │ - User input            │                                   │
         │────────────────────────►│                                   │
         │                         │                                   │
         │                         │ Send to OpenAI                    │
         │                         │──────────────────────────────────►│
         │                         │                                   │
         │                         │◄──────────────────────────────────│
         │                         │  "LEGAL_RESEARCH" or              │
         │◄────────────────────────│  "CONTRACT_ANALYSIS" or           │
         │                         │  "DOCUMENT_DRAFTING" or           │
         │                         │  "GENERAL_LEGAL"                  │
         │                         │                                   │
         │ parseAgentType()        │                                   │
         │ Convert string to       │                                   │
         │ AgentType enum          │                                   │
         │                         │                                   │
         ▼                         │                                   │
   Return AgentType                │                                   │
                                   │                                   │


   ROUTING KEYWORDS:
   ┌─────────────────────────────────────────────────────────────────┐
   │ LEGAL_RESEARCH:   case law, statute, regulation, precedent,    │
   │                   judicial, court decision, legal authority     │
   ├─────────────────────────────────────────────────────────────────┤
   │ CONTRACT_ANALYSIS: contract, agreement, clause, NDA, lease,    │
   │                    terms, liability, warranty, indemnity        │
   ├─────────────────────────────────────────────────────────────────┤
   │ DOCUMENT_DRAFTING: draft, write, prepare, template, create,    │
   │                    notice, letter, agreement, document          │
   ├─────────────────────────────────────────────────────────────────┤
   │ GENERAL_LEGAL:     explain, what is, how does, legal concept,  │
   │                    rights, process, general question            │
   └─────────────────────────────────────────────────────────────────┘
```

---

## 6. Data Flow

### 6.1 Request Processing Pipeline

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           REQUEST PROCESSING PIPELINE                        │
└─────────────────────────────────────────────────────────────────────────────┘

  1. REQUEST RECEPTION
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  Client HTTP Request                                                     │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  POST /api/chat/stream                                          │    │
  │  │  Content-Type: application/json                                 │    │
  │  │  Accept: text/event-stream                                      │    │
  │  │                                                                 │    │
  │  │  {                                                              │    │
  │  │    "message": "Review this NDA for potential risks",            │    │
  │  │    "sessionId": "abc123-def456"                                 │    │
  │  │  }                                                              │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  2. MESSAGE PERSISTENCE
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  PostgresChatMemory.add()                                               │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  INSERT INTO chat_messages                                      │    │
  │  │  (session_id, message_type, content, created_at)                │    │
  │  │  VALUES ('abc123-def456', 'USER', 'Review this NDA...', NOW())  │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  3. COMPLEXITY ANALYSIS
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  RoutingWorkflow.isComplexQuery()                                       │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  Indicators of complexity:                                      │    │
  │  │  - Multiple distinct tasks                                      │    │
  │  │  - Cross-domain requirements                                    │    │
  │  │  - Phrases: "and also", "then", "compare", "analyze and draft"  │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                    ┌─────────────────┴─────────────────┐
                    ▼                                   ▼
  4a. SIMPLE QUERY                              4b. COMPLEX QUERY
  ┌──────────────────────────┐                  ┌──────────────────────────┐
  │  RoutingWorkflow.route() │                  │  OrchestratorWorkers     │
  │                          │                  │  Workflow.process()      │
  │  LLM classifies query    │                  │                          │
  │  Returns: AgentType      │                  │  - Decompose task        │
  │                          │                  │  - Execute in parallel   │
  │  Single Agent processes  │                  │  - Synthesize results    │
  └──────────────────────────┘                  └──────────────────────────┘
                    │                                   │
                    └─────────────────┬─────────────────┘
                                      ▼
  5. AGENT PROCESSING
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  AbstractLegalAgent.processStream()                                     │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  Messages = [                                                   │    │
  │  │    SystemMessage(AGENT_SYSTEM_PROMPT),                          │    │
  │  │    ...conversationHistory,                                      │    │
  │  │    UserMessage(userInput)                                       │    │
  │  │  ]                                                              │    │
  │  │                                                                 │    │
  │  │  return chatModel.stream(new Prompt(messages))                  │    │
  │  │         .map(response -> response.getResult().getOutput())      │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  6. STREAMING RESPONSE
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  Server-Sent Events (SSE)                                               │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  data: This NDA contains several                                │    │
  │  │  data:  key provisions that                                     │    │
  │  │  data:  require attention...                                    │    │
  │  │  data: [DONE]                                                   │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  7. RESPONSE PERSISTENCE
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  PostgresChatMemory.add() [On stream completion]                        │
  │  ┌─────────────────────────────────────────────────────────────────┐    │
  │  │  INSERT INTO chat_messages                                      │    │
  │  │  (session_id, message_type, content, created_at)                │    │
  │  │  VALUES ('abc123-def456', 'ASSISTANT', 'This NDA...', NOW())    │    │
  │  └─────────────────────────────────────────────────────────────────┘    │
  └─────────────────────────────────────────────────────────────────────────┘
```

### 6.2 Multi-Agent Orchestration Flow

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      MULTI-AGENT ORCHESTRATION FLOW                          │
└─────────────────────────────────────────────────────────────────────────────┘

  INPUT: "Analyze this employment contract and draft a termination notice"

  ┌─────────────────────────────────────────────────────────────────────────┐
  │  PHASE 1: ANALYSIS & DECOMPOSITION                                       │
  │                                                                          │
  │  Orchestrator Agent analyzes the request:                                │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  {                                                                │  │
  │  │    "analysis": "This request requires contract analysis          │  │
  │  │                 followed by document drafting",                   │  │
  │  │    "subTasks": [                                                  │  │
  │  │      {                                                            │  │
  │  │        "agentType": "CONTRACT_ANALYSIS",                          │  │
  │  │        "taskDescription": "Analyze the employment contract,       │  │
  │  │                            identify key terms and termination     │  │
  │  │                            provisions",                           │  │
  │  │        "priority": 1                                              │  │
  │  │      },                                                           │  │
  │  │      {                                                            │  │
  │  │        "agentType": "DOCUMENT_DRAFTING",                          │  │
  │  │        "taskDescription": "Draft a termination notice based       │  │
  │  │                            on the contract terms identified",     │  │
  │  │        "priority": 2                                              │  │
  │  │      }                                                            │  │
  │  │    ]                                                              │  │
  │  │  }                                                                │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  PHASE 2: PARALLEL EXECUTION                                             │
  │                                                                          │
  │  Priority 1 Tasks (Execute First):                                       │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  ContractAnalysisAgent.process()                                  │  │
  │  │  ────────────────────────────────                                 │  │
  │  │  Input: "Analyze the employment contract..."                      │  │
  │  │  Output: {                                                        │  │
  │  │    agentType: CONTRACT_ANALYSIS,                                  │  │
  │  │    result: "The contract contains a 30-day notice period...",     │  │
  │  │    success: true                                                  │  │
  │  │  }                                                                │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  │                                                                          │
  │  Priority 2 Tasks (Execute After Priority 1):                            │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  DocumentDraftingAgent.process()                                  │  │
  │  │  ─────────────────────────────────                                │  │
  │  │  Input: "Draft a termination notice..."                           │  │
  │  │  Output: {                                                        │  │
  │  │    agentType: DOCUMENT_DRAFTING,                                  │  │
  │  │    result: "TERMINATION NOTICE\n\nDate: [DATE]\n...",             │  │
  │  │    success: true                                                  │  │
  │  │  }                                                                │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  PHASE 3: SYNTHESIS                                                      │
  │                                                                          │
  │  Synthesizer Agent combines results:                                     │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  INPUT TO SYNTHESIZER:                                            │  │
  │  │  - Original request                                               │  │
  │  │  - ContractAnalysisAgent result                                   │  │
  │  │  - DocumentDraftingAgent result                                   │  │
  │  │                                                                   │  │
  │  │  OUTPUT:                                                          │  │
  │  │  "## Contract Analysis Summary                                    │  │
  │  │                                                                   │  │
  │  │   Based on my review of the employment contract, I found:         │  │
  │  │   - 30-day notice period required for termination                 │  │
  │  │   - ...                                                           │  │
  │  │                                                                   │  │
  │  │   ## Draft Termination Notice                                     │  │
  │  │                                                                   │  │
  │  │   TERMINATION NOTICE                                              │  │
  │  │   Date: [DATE]                                                    │  │
  │  │   ..."                                                            │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
```

---

## 7. Package Structure

```
com.advansys.legal_ai_assistant/
│
├── LegalAiAssistantApplication.java     # Spring Boot entry point
│
├── config/                               # Configuration classes
│   └── TestcontainersConfiguration.java  # PostgreSQL/PGVector container setup
│
├── controller/                           # REST API layer
│   └── ChatController.java               # SSE streaming & routing endpoints
│
├── service/                              # Business logic layer
│   ├── AgentOrchestratorService.java     # Main orchestration service
│   ├── AiChatService.java                # OpenAI integration service
│   └── PostgresChatMemory.java           # Chat history persistence
│
├── agent/                                # Agent system
│   ├── LegalAgent.java                   # Agent interface
│   ├── AbstractLegalAgent.java           # Base implementation
│   ├── AgentType.java                    # Agent type enumeration
│   ├── AgentResponse.java                # Response DTO
│   └── impl/                             # Concrete implementations
│       ├── LegalResearchAgent.java
│       ├── ContractAnalysisAgent.java
│       ├── DocumentDraftingAgent.java
│       └── GeneralLegalAgent.java
│
├── workflow/                             # Workflow orchestration
│   ├── RoutingWorkflow.java              # Query routing logic
│   ├── OrchestratorWorkersWorkflow.java  # Multi-agent coordination
│   ├── OrchestratorResponse.java         # Decomposition response DTO
│   └── WorkerResult.java                 # Worker execution result DTO
│
├── model/                                # JPA entities
│   └── ChatMessage.java                  # Chat message entity
│
├── repository/                           # Data access layer
│   └── ChatMessageRepository.java        # Chat message repository
│
└── dto/                                  # Data transfer objects
    ├── ChatRequest.java                  # Incoming request DTO
    └── ChatResponse.java                 # Outgoing response DTO

resources/
├── application.properties                # Application configuration
├── static/                               # Static assets
│   ├── css/
│   │   └── chat.css                      # UI styles
│   └── js/
│       └── chat.js                       # Frontend logic
└── templates/
    └── chat.html                         # Thymeleaf template
```

---

## 8. Core Components

### 8.1 ChatController

**Location**: `controller/ChatController.java`

**Responsibility**: REST API gateway for all client interactions

**Endpoints**:

| Method | Path | Description | Response Type |
|--------|------|-------------|---------------|
| GET | `/` | Serves chat HTML interface | HTML |
| POST | `/api/chat/stream` | Streams chat responses | SSE (text/event-stream) |
| POST | `/api/chat/route` | Detects appropriate agent | JSON |

**Key Features**:
- Server-Sent Events (SSE) for real-time streaming
- Session-based conversation management
- Comprehensive request/response logging

### 8.2 AgentOrchestratorService

**Location**: `service/AgentOrchestratorService.java`

**Responsibility**: Central orchestration hub for all agent operations

**Key Methods**:

```java
// Synchronous request handling
AgentResponse processRequest(ChatRequest request)

// Streaming response (returns reactive Flux)
Flux<String> streamRequest(ChatRequest request)

// Get routing decision for a query
AgentType getRouteForQuery(String query)

// Check if query requires multiple agents
boolean isComplexQuery(String query)

// Clear session conversation history
void clearSession(String sessionId)
```

**Orchestration Logic**:
1. Saves incoming user message to chat history
2. Retrieves conversation history for context
3. Determines query complexity
4. Routes to appropriate workflow (single-agent or multi-agent)
5. Saves assistant response on completion

### 8.3 PostgresChatMemory

**Location**: `service/PostgresChatMemory.java`

**Responsibility**: Implements Spring AI's `ChatMemory` interface for persistent conversation history

**Key Features**:
- Stores all messages in PostgreSQL
- Maintains message ordering via timestamps
- Supports session-based isolation
- Converts between Spring AI Message types and JPA entities

---

## 9. Agent System

### 9.1 Agent Architecture Overview

The agent system follows the **Template Method Pattern** where `AbstractLegalAgent` provides the common algorithm structure and concrete agents provide domain-specific prompts.

### 9.2 LegalAgent Interface

```java
public interface LegalAgent {
    AgentType getAgentType();
    String getSystemPrompt();
    AgentResponse process(String userInput, List<Message> history);
    Flux<String> processStream(String userInput, List<Message> history);
}
```

### 9.3 AbstractLegalAgent

**Core Processing Logic**:

```
buildMessages()
┌─────────────────────────────────────────────────────────────────┐
│  1. SystemMessage(getSystemPrompt())   ← Domain-specific prompt │
│  2. ...conversationHistory             ← Context from DB        │
│  3. UserMessage(userInput)             ← Current query          │
└─────────────────────────────────────────────────────────────────┘
              │
              ▼
chatModel.stream(new Prompt(messages))
              │
              ▼
Flux<String> ← Streamed response chunks
```

### 9.4 Specialized Agents

#### LegalResearchAgent
- **Domain**: Case law, statutes, regulations, legal precedents
- **Capabilities**:
  - Analyzes legal questions and identifies relevant authorities
  - Searches case law and judicial decisions
  - Interprets statutes and regulations
  - Compares jurisdiction-specific approaches
  - Distinguishes binding vs. persuasive authority

#### ContractAnalysisAgent
- **Domain**: Contract review and risk assessment
- **Capabilities**:
  - Reviews and analyzes contracts/agreements
  - Identifies risks, liabilities, unfavorable terms
  - Explains clauses in plain language
  - Compares contract terms against standards
  - Analyzes: parties, scope, payment, term, warranties, liability, IP, confidentiality, dispute resolution

#### DocumentDraftingAgent
- **Domain**: Legal document creation
- **Capabilities**:
  - Drafts contracts, agreements, NDAs
  - Writes legal letters and correspondence
  - Creates notices and declarations
  - Prepares corporate documents
  - Uses `[BRACKETS]` for client-specific information
  - Includes signature blocks and jurisdiction notes

#### GeneralLegalAgent
- **Domain**: General legal guidance
- **Capabilities**:
  - Explains legal concepts and terminology
  - Answers general legal questions
  - Provides guidance on processes and procedures
  - Helps identify when specialized assistance is needed

---

## 10. Workflow Orchestration

### 10.1 RoutingWorkflow

**Purpose**: Classify user queries and route to appropriate agents

**Routing Mechanism**:
- Uses LLM-based classification (meta-agent approach)
- System prompt defines agent capabilities and keywords
- Returns `AgentType` enum value

**Keyword Mapping**:

| Agent Type | Keywords |
|------------|----------|
| LEGAL_RESEARCH | case law, statute, regulation, precedent, judicial |
| CONTRACT_ANALYSIS | contract, agreement, clause, NDA, lease, terms |
| DOCUMENT_DRAFTING | draft, write, prepare, template, create, notice |
| GENERAL_LEGAL | explain, what is, how does, rights, process |

### 10.2 OrchestratorWorkersWorkflow

**Purpose**: Handle complex queries requiring multiple agents

**Three-Phase Process**:

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           ORCHESTRATOR WORKFLOW                              │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  PHASE 1: ANALYSIS & DECOMPOSITION                                          │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │  • Analyze complex user request                                     │   │
│  │  • Break down into 2-4 focused subtasks                             │   │
│  │  • Assign appropriate agent type to each subtask                    │   │
│  │  • Set execution priority (1 = highest)                             │   │
│  │  • Output: OrchestratorResponse { analysis, subTasks[] }            │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                    │                                        │
│                                    ▼                                        │
│  PHASE 2: PARALLEL EXECUTION                                                │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │  • Group tasks by priority level                                    │   │
│  │  • Execute same-priority tasks in parallel (4 threads)              │   │
│  │  • Execute different priorities sequentially                        │   │
│  │  • Collect WorkerResult from each agent                             │   │
│  │  • Output: List<WorkerResult>                                       │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                    │                                        │
│                                    ▼                                        │
│  PHASE 3: SYNTHESIS                                                         │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │  • Combine all worker results                                       │   │
│  │  • Eliminate redundancy                                             │   │
│  │  • Organize logically                                               │   │
│  │  • Generate coherent final response                                 │   │
│  │  • Output: String (final response)                                  │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 11. Data Persistence Layer

### 11.1 ChatMessage Entity

**Table**: `chat_messages`

| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key (auto-generated) |
| session_id | VARCHAR | Conversation identifier |
| message_type | VARCHAR | USER, ASSISTANT, or SYSTEM |
| content | TEXT | Full message text |
| created_at | TIMESTAMP | Message timestamp |
| metadata | TEXT | Optional JSON metadata |

### 11.2 ChatMessageRepository

**Methods**:

```java
// Get all messages for a session, ordered by time
List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);

// Delete all messages for a session
void deleteBySessionId(String sessionId);

// Count messages in a session
long countBySessionId(String sessionId);
```

### 11.3 Database Schema

```sql
CREATE TABLE chat_messages (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(255) NOT NULL,
    message_type VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    metadata TEXT,

    INDEX idx_session_id (session_id),
    INDEX idx_created_at (created_at)
);
```

---

## 12. Session Document Upload System

The Session Document Upload System enables users to upload documents during a chat session that can be used as context for AI responses. Documents are stored temporarily (session-scoped) and are automatically cleaned up when sessions expire.

### 12.1 System Overview

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    SESSION DOCUMENT UPLOAD ARCHITECTURE                      │
└─────────────────────────────────────────────────────────────────────────────┘

  ┌─────────────────────────────────────────────────────────────────────────┐
  │                              USER INTERFACE                              │
  │                                                                          │
  │   ┌──────────────────────┐    ┌────────────────────────────────────┐    │
  │   │  Document Upload     │    │         Chat Interface              │    │
  │   │  (Drag & Drop/Browse)│    │   (Uses uploaded docs as context)  │    │
  │   └──────────┬───────────┘    └────────────────┬───────────────────┘    │
  └──────────────┼─────────────────────────────────┼────────────────────────┘
                 │                                 │
                 ▼                                 ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │                              API LAYER                                   │
  │                                                                          │
  │   ┌────────────────────────────┐    ┌────────────────────────────────┐  │
  │   │ SessionDocumentController  │    │       ChatController           │  │
  │   │ POST /api/session/docs     │    │  (retrieves session context)   │  │
  │   └────────────┬───────────────┘    └───────────────┬────────────────┘  │
  └────────────────┼────────────────────────────────────┼────────────────────┘
                   │                                    │
                   ▼                                    ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │                           SERVICE LAYER                                  │
  │                                                                          │
  │   ┌──────────────────────────────┐   ┌────────────────────────────────┐ │
  │   │SessionDocumentIngestionService│   │SessionDocumentRetrievalService │ │
  │   │  - File validation           │   │  - Query embedding generation  │ │
  │   │  - Text extraction           │   │  - Cosine similarity search    │ │
  │   │  - Chunking                  │   │  - Context formatting          │ │
  │   │  - Embedding generation      │   │                                │ │
  │   └───────────────┬──────────────┘   └──────────────┬─────────────────┘ │
  │                   │                                 │                    │
  │   ┌───────────────┼─────────────────────────────────┼───────────────────┐│
  │   │               ▼                                 ▼                   ││
  │   │         ┌──────────────────────────────────────────┐                ││
  │   │         │          SessionDocumentStore            │                ││
  │   │         │   (In-Memory ConcurrentHashMap Storage)  │                ││
  │   │         │   - Session → Documents mapping          │                ││
  │   │         │   - Session → Chunks mapping             │                ││
  │   │         └──────────────────────────────────────────┘                ││
  │   └─────────────────────────────────────────────────────────────────────┘│
  │                                                                          │
  │   ┌────────────────────────────┐   ┌────────────────────────────────┐   │
  │   │SessionDocumentStorageService│   │SessionDocumentCleanupService  │   │
  │   │  - File system operations  │   │  - Scheduled cleanup (30 min) │   │
  │   │  - Session-based folders   │   │  - Orphan session removal     │   │
  │   └────────────────────────────┘   └────────────────────────────────┘   │
  └─────────────────────────────────────────────────────────────────────────┘
                   │
                   ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │                         EXTERNAL SERVICES                                │
  │                                                                          │
  │   ┌────────────────────────────┐   ┌────────────────────────────────┐   │
  │   │      HybridOCRService      │   │       EmbeddingModel           │   │
  │   │  - Apache Tika (PDF/DOCX)  │   │   (OpenAI text-embedding)      │   │
  │   │  - Text extraction         │   │   - Vector generation          │   │
  │   └────────────────────────────┘   └────────────────────────────────┘   │
  └─────────────────────────────────────────────────────────────────────────┘
```

### 12.2 Component Responsibilities

| Component | Responsibility |
|-----------|----------------|
| **SessionDocumentController** | REST API endpoints for upload, list, delete operations |
| **SessionDocumentIngestionService** | Orchestrates document processing pipeline: validation, storage, text extraction, chunking, embedding |
| **SessionDocumentRetrievalService** | Retrieves relevant context from session documents using vector similarity search |
| **SessionDocumentStore** | Thread-safe in-memory storage for documents and chunks using ConcurrentHashMap |
| **SessionDocumentStorageService** | File system operations - stores files in session-specific subdirectories |
| **SessionDocumentCleanupService** | Scheduled cleanup of expired sessions (default: 2 hours) |

### 12.3 Class Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                       SESSION DOCUMENT CLASS HIERARCHY                       │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                      SessionDocument                             │
├─────────────────────────────────────────────────────────────────┤
│ - id: String (UUID)                                              │
│ - sessionId: String                                              │
│ - originalFileName: String                                       │
│ - contentType: String                                            │
│ - fileSize: long                                                 │
│ - extractedText: String                                          │
│ - chunks: List<SessionDocumentChunk>                             │
│ - status: ProcessingStatus                                       │
│ - uploadedAt: LocalDateTime                                      │
│ - processedAt: LocalDateTime                                     │
│ - errorMessage: String                                           │
│ - storedFileName: String                                         │
├─────────────────────────────────────────────────────────────────┤
│ + markAsProcessing(): void                                       │
│ + markAsCompleted(): void                                        │
│ + markAsFailed(errorMessage: String): void                       │
│ + getChunkCount(): int                                           │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    SessionDocumentChunk                          │
├─────────────────────────────────────────────────────────────────┤
│ - id: String (UUID)                                              │
│ - documentId: String                                             │
│ - sessionId: String                                              │
│ - chunkIndex: int                                                │
│ - text: String                                                   │
│ - embedding: float[]                                             │
│ - metadata: Map<String, Object>                                  │
├─────────────────────────────────────────────────────────────────┤
│ + hasEmbedding(): boolean                                        │
│ + addMetadata(key: String, value: Object): void                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                      <<enumeration>>                             │
│                     ProcessingStatus                             │
├─────────────────────────────────────────────────────────────────┤
│ PENDING                                                          │
│ PROCESSING                                                       │
│ COMPLETED                                                        │
│ FAILED                                                           │
└─────────────────────────────────────────────────────────────────┘
```

### 12.4 Service Layer Classes

```
┌─────────────────────────────────────────────────────────────────┐
│               SessionDocumentIngestionService                    │
├─────────────────────────────────────────────────────────────────┤
│ - documentStore: SessionDocumentStore                            │
│ - storageService: SessionDocumentStorageService                  │
│ - hybridOCRService: HybridOCRService                             │
│ - chunkingService: ChunkingService                               │
│ - embeddingModel: EmbeddingModel                                 │
│ - maxDocsPerSession: int (default: 5)                            │
│ - maxFileSize: long (default: 25MB)                              │
├─────────────────────────────────────────────────────────────────┤
│ + ingestDocument(sessionId, file): SessionDocument               │
│ + deleteDocument(sessionId, documentId): void                    │
│ + getSessionDocuments(sessionId): List<SessionDocument>          │
│ + clearSessionDocuments(sessionId): void                         │
│ + isSupportedFileType(contentType): boolean                      │
│ - validateFile(file, sessionId): void                            │
│ - chunkDocument(document, text): List<Document>                  │
│ - createChunkWithEmbedding(doc, sessionId, idx, text): Chunk     │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│               SessionDocumentRetrievalService                    │
├─────────────────────────────────────────────────────────────────┤
│ - documentStore: SessionDocumentStore                            │
│ - embeddingModel: EmbeddingModel                                 │
│ - topK: int (default: 5)                                         │
│ - similarityThreshold: double (default: 0.7)                     │
├─────────────────────────────────────────────────────────────────┤
│ + retrieveSessionContext(sessionId, query): String               │
│ + hasSessionDocuments(sessionId): boolean                        │
│ + getSessionDocuments(sessionId): List<SessionDocument>          │
│ + getSessionChunkCount(sessionId): int                           │
│ - cosineSimilarity(a: float[], b: float[]): double               │
│ - formatContext(scoredChunks: List<ScoredChunk>): String         │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                   SessionDocumentStore                           │
├─────────────────────────────────────────────────────────────────┤
│ - sessionDocuments: ConcurrentHashMap<String, List<Document>>    │
│ - sessionChunks: ConcurrentHashMap<String, List<Chunk>>          │
├─────────────────────────────────────────────────────────────────┤
│ + addDocument(sessionId, document): void                         │
│ + getDocuments(sessionId): List<SessionDocument>                 │
│ + getDocument(sessionId, documentId): SessionDocument            │
│ + addChunk(sessionId, chunk): void                               │
│ + getChunks(sessionId): List<SessionDocumentChunk>               │
│ + removeSession(sessionId): void                                 │
│ + removeDocument(sessionId, documentId): void                    │
│ + hasDocuments(sessionId): boolean                               │
│ + getDocumentCount(sessionId): int                               │
│ + updateDocument(sessionId, document): void                      │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│              SessionDocumentStorageService                       │
├─────────────────────────────────────────────────────────────────┤
│ - storageLocation: Path                                          │
├─────────────────────────────────────────────────────────────────┤
│ + storeFile(sessionId, file): String                             │
│ + loadFile(sessionId, fileName): Resource                        │
│ + deleteFile(sessionId, fileName): void                          │
│ + deleteSessionFiles(sessionId): void                            │
│ + getSessionPath(sessionId): Path                                │
│ + hasFiles(sessionId): boolean                                   │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│              SessionDocumentCleanupService                       │
├─────────────────────────────────────────────────────────────────┤
│ - documentStore: SessionDocumentStore                            │
│ - storageService: SessionDocumentStorageService                  │
│ - cleanupIntervalMs: long (default: 30 min)                      │
├─────────────────────────────────────────────────────────────────┤
│ + cleanupSession(sessionId): void                                │
│ + cleanupOrphanedSessions(): void  [@Scheduled]                  │
│ + getStorageStats(): SessionStorageStats                         │
│ - isSessionOrphaned(sessionId): boolean                          │
└─────────────────────────────────────────────────────────────────┘
```

### 12.5 Document Upload Flow (Sequence Diagram)

```
┌──────┐   ┌────────────────────┐   ┌────────────────────┐   ┌────────────────┐   ┌──────────────┐   ┌───────────────┐
│Client│   │SessionDocController│   │IngestionService    │   │StorageService  │   │HybridOCR     │   │EmbeddingModel │
└──┬───┘   └─────────┬──────────┘   └─────────┬──────────┘   └───────┬────────┘   └──────┬───────┘   └───────┬───────┘
   │                 │                        │                      │                   │                   │
   │ POST /upload    │                        │                      │                   │                   │
   │ {file,sessionId}│                        │                      │                   │                   │
   │────────────────►│                        │                      │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │ ingestDocument()       │                      │                   │                   │
   │                 │───────────────────────►│                      │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 1. validateFile()    │                   │                   │
   │                 │                        │    (type, size, limit)                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 2. storeFile()       │                   │                   │
   │                 │                        │─────────────────────►│                   │                   │
   │                 │                        │◄─────────────────────│                   │                   │
   │                 │                        │    storedFileName    │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 3. addDocument()     │                   │                   │
   │                 │                        │    to SessionDocStore│                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 4. extractText()     │                   │                   │
   │                 │                        │──────────────────────────────────────────►│                   │
   │                 │                        │◄─────────────────────────────────────────│                   │
   │                 │                        │    ExtractionResult  │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 5. chunkDocument()   │                   │                   │
   │                 │                        │    (ChunkingService) │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 6. For each chunk:   │                   │                   │
   │                 │                        │    embed(text)       │                   │                   │
   │                 │                        │────────────────────────────────────────────────────────────►│
   │                 │                        │◄───────────────────────────────────────────────────────────│
   │                 │                        │    float[] embedding │                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 7. addChunk()        │                   │                   │
   │                 │                        │    to SessionDocStore│                   │                   │
   │                 │                        │                      │                   │                   │
   │                 │                        │ 8. markAsCompleted() │                   │                   │
   │                 │◄───────────────────────│                      │                   │                   │
   │                 │   SessionDocument      │                      │                   │                   │
   │◄────────────────│                        │                      │                   │                   │
   │  UploadResponse │                        │                      │                   │                   │
```

### 12.6 Context Retrieval Flow (Sequence Diagram)

```
┌──────┐   ┌──────────────┐   ┌─────────────────────┐   ┌────────────────┐   ┌───────────────┐
│Client│   │ChatController│   │RetrievalService     │   │SessionDocStore │   │EmbeddingModel │
└──┬───┘   └──────┬───────┘   └──────────┬──────────┘   └───────┬────────┘   └───────┬───────┘
   │              │                      │                      │                    │
   │ POST /chat   │                      │                      │                    │
   │ {message}    │                      │                      │                    │
   │─────────────►│                      │                      │                    │
   │              │                      │                      │                    │
   │              │ retrieveSessionContext(sessionId, query)    │                    │
   │              │─────────────────────►│                      │                    │
   │              │                      │                      │                    │
   │              │                      │ getChunks(sessionId) │                    │
   │              │                      │─────────────────────►│                    │
   │              │                      │◄─────────────────────│                    │
   │              │                      │   List<Chunk>        │                    │
   │              │                      │                      │                    │
   │              │                      │ embed(query)         │                    │
   │              │                      │───────────────────────────────────────────►│
   │              │                      │◄──────────────────────────────────────────│
   │              │                      │   float[] queryEmbedding                  │
   │              │                      │                      │                    │
   │              │                      │ For each chunk:      │                    │
   │              │                      │   cosineSimilarity() │                    │
   │              │                      │                      │                    │
   │              │                      │ Filter by threshold  │                    │
   │              │                      │ Sort by score (desc) │                    │
   │              │                      │ Take top-K           │                    │
   │              │                      │                      │                    │
   │              │                      │ formatContext()      │                    │
   │              │◄─────────────────────│                      │                    │
   │              │  "=== UPLOADED DOCS ===" context            │                    │
   │              │                      │                      │                    │
   │              │ Include context in LLM prompt               │                    │
   │◄─────────────│                      │                      │                    │
   │  AI Response │                      │                      │                    │
```

### 12.7 Document Processing Pipeline

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      DOCUMENT PROCESSING PIPELINE                            │
└─────────────────────────────────────────────────────────────────────────────┘

  INPUT: MultipartFile (PDF, DOCX, DOC, TXT)

  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 1: VALIDATION                                                      │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  • Check file type (PDF, DOCX, DOC, TXT)                          │  │
  │  │  • Check file size (max 25MB)                                     │  │
  │  │  • Check session document limit (max 5 per session)               │  │
  │  │  • Reject if validation fails → IllegalArgumentException          │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 2: FILE STORAGE                                                    │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  • Create session subdirectory: ./uploads/session-documents/{id}  │  │
  │  │  • Generate unique filename: {UUID}_{originalName}                │  │
  │  │  • Store file to disk                                             │  │
  │  │  • Create SessionDocument record (status: PROCESSING)             │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 3: TEXT EXTRACTION                                                 │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  HybridOCRService.extractText()                                   │  │
  │  │  ├─ PDF → Apache Tika PDF Parser                                  │  │
  │  │  ├─ DOCX → Apache Tika Office Parser                              │  │
  │  │  └─ TXT → Direct text read                                        │  │
  │  │                                                                   │  │
  │  │  Output: ExtractionResult { text, pageCount, success, error }     │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 4: CHUNKING                                                        │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  ChunkingService.chunkDocuments()                                 │  │
  │  │                                                                   │  │
  │  │  Configuration:                                                   │  │
  │  │  • Chunk size: 1000 characters                                    │  │
  │  │  • Overlap: 200 characters                                        │  │
  │  │                                                                   │  │
  │  │  Output: List<Document> with metadata:                            │  │
  │  │  • document_id, file_name, session_id, content_type               │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 5: EMBEDDING GENERATION                                            │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  For each chunk:                                                  │  │
  │  │    EmbeddingModel.embed(chunkText)                                │  │
  │  │                                                                   │  │
  │  │  Output: float[] embedding (1536 dimensions for OpenAI)           │  │
  │  │                                                                   │  │
  │  │  Create SessionDocumentChunk:                                     │  │
  │  │  • id, documentId, sessionId, chunkIndex                          │  │
  │  │  • text, embedding, metadata                                      │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  STEP 6: IN-MEMORY STORAGE                                               │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  SessionDocumentStore:                                            │  │
  │  │                                                                   │  │
  │  │  sessionDocuments: {                                              │  │
  │  │    "session-abc": [SessionDocument1, SessionDocument2, ...]       │  │
  │  │  }                                                                │  │
  │  │                                                                   │  │
  │  │  sessionChunks: {                                                 │  │
  │  │    "session-abc": [Chunk1, Chunk2, Chunk3, ...]                   │  │
  │  │  }                                                                │  │
  │  │                                                                   │  │
  │  │  Update document status: COMPLETED                                │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘

  OUTPUT: SessionDocument (status: COMPLETED, chunks: [...])
```

### 12.8 Vector Similarity Search

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                       VECTOR SIMILARITY SEARCH                               │
└─────────────────────────────────────────────────────────────────────────────┘

  INPUT: User Query + Session ID

  ┌─────────────────────────────────────────────────────────────────────────┐
  │  1. QUERY EMBEDDING                                                      │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  queryEmbedding = embeddingModel.embed(userQuery)                 │  │
  │  │  → float[1536]                                                    │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  2. COSINE SIMILARITY CALCULATION                                        │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  For each chunk in session:                                       │  │
  │  │                                                                   │  │
  │  │              A · B           Σ(aᵢ × bᵢ)                           │  │
  │  │  cos(θ) = ─────────── = ───────────────────                       │  │
  │  │           ‖A‖ × ‖B‖     √Σ(aᵢ²) × √Σ(bᵢ²)                         │  │
  │  │                                                                   │  │
  │  │  Where:                                                           │  │
  │  │    A = query embedding                                            │  │
  │  │    B = chunk embedding                                            │  │
  │  │                                                                   │  │
  │  │  Score range: -1.0 to 1.0 (higher = more similar)                 │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  3. FILTERING & RANKING                                                  │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  • Filter: score >= similarityThreshold (default: 0.7)            │  │
  │  │  • Sort: by score descending                                      │  │
  │  │  • Limit: top-K results (default: 5)                              │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘
                                      │
                                      ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │  4. CONTEXT FORMATTING                                                   │
  │  ┌───────────────────────────────────────────────────────────────────┐  │
  │  │  === UPLOADED DOCUMENTS CONTEXT ===                               │  │
  │  │                                                                   │  │
  │  │  --- Source 1: contract.pdf ---                                   │  │
  │  │  [Chunk text content...]                                          │  │
  │  │                                                                   │  │
  │  │  --- Source 2: agreement.docx ---                                 │  │
  │  │  [Chunk text content...]                                          │  │
  │  │                                                                   │  │
  │  │  === END OF UPLOADED DOCUMENTS ===                                │  │
  │  └───────────────────────────────────────────────────────────────────┘  │
  └─────────────────────────────────────────────────────────────────────────┘

  OUTPUT: Formatted context string (injected into LLM prompt)
```

### 12.9 Session Document API Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/api/session/documents/upload` | Upload a document | `multipart/form-data: file, sessionId` | `SessionDocumentUploadResponse` |
| GET | `/api/session/documents/{sessionId}` | List session documents | Path: `sessionId` | `List<SessionDocumentInfo>` |
| DELETE | `/api/session/documents/{sessionId}/{documentId}` | Delete specific document | Path: `sessionId, documentId` | `204 No Content` |
| DELETE | `/api/session/documents/{sessionId}` | Clear all session documents | Path: `sessionId` | `204 No Content` |

### 12.10 Configuration Properties

```properties
# Session Document Storage
legal.session-documents.storage-path=./uploads/session-documents
legal.session-documents.max-per-session=5
legal.session-documents.max-size=26214400  # 25MB

# Cleanup Schedule
legal.session-documents.cleanup-interval=1800000  # 30 minutes

# RAG Retrieval Settings
rag.retrieval.top-k=5
rag.retrieval.similarity-threshold=0.7
```

### 12.11 Supported File Types

| Content Type | Extension | Parser |
|--------------|-----------|--------|
| `application/pdf` | .pdf | Apache Tika PDF Parser |
| `application/vnd.openxmlformats-officedocument.wordprocessingml.document` | .docx | Apache Tika Office Parser |
| `application/msword` | .doc | Apache Tika Office Parser |
| `text/plain` | .txt | Direct Text Read |

---

## 13. API Reference

### 13.1 Stream Chat

**Endpoint**: `POST /api/chat/stream`

**Request**:
```json
{
  "message": "string",
  "sessionId": "string"
}
```

**Response**: Server-Sent Events (SSE)
```
data: First chunk of response
data: Second chunk of response
data: ...
data: [DONE]
```

**Content-Type**: `text/event-stream`

### 13.2 Get Route

**Endpoint**: `POST /api/chat/route`

**Request**:
```json
{
  "message": "string",
  "sessionId": "string"
}
```

**Response**:
```json
{
  "content": null,
  "agentType": "CONTRACT_ANALYSIS",
  "success": true,
  "error": null
}
```

### 13.3 Chat Interface

**Endpoint**: `GET /`

**Response**: HTML page (chat.html template)

---

## 14. Configuration

### 14.1 Application Properties

```properties
# OpenAI Configuration
spring.ai.openai.api-key=${OPENAI_API_KEY}

# Database Configuration (via Testcontainers)
spring.datasource.url=jdbc:postgresql://localhost:5432/legal_ai
spring.datasource.username=postgres
spring.datasource.password=postgres

# JPA/Hibernate
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false

# PGVector Configuration
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536

# Logging
logging.level.com.advansys=DEBUG
logging.level.org.springframework.ai=DEBUG
```

### 14.2 Testcontainers Configuration

The application uses Testcontainers for automatic PostgreSQL + PGVector provisioning:

```java
@TestConfiguration
public class TestcontainersConfiguration {
    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>("pgvector/pgvector:pg17")
            .withDatabaseName("legal_ai")
            .withUsername("postgres")
            .withPassword("postgres");
    }
}
```

---

## 15. Technology Stack

### 14.1 Backend

| Technology | Version | Purpose |
|------------|---------|---------|
| Java | 25 | Programming language |
| Spring Boot | 3.5.0-SNAPSHOT | Application framework |
| Spring AI | 1.1.0 | LLM integration framework |
| Spring Data JPA | 3.x | Data persistence |
| PostgreSQL | 17 | Primary database |
| PGVector | - | Vector embeddings storage |
| Testcontainers | - | Container orchestration |

### 14.2 Frontend

| Technology | Purpose |
|------------|---------|
| HTML5 | Structure |
| CSS3 | Styling (responsive design) |
| JavaScript (ES6+) | Client-side logic |
| Thymeleaf | Server-side templating |
| Marked.js | Markdown rendering |
| Highlight.js | Code syntax highlighting |

### 14.3 External Services

| Service | Purpose |
|---------|---------|
| OpenAI API | LLM inference (GPT-4/GPT-3.5) |

### 14.4 Build Tools

| Tool | Purpose |
|------|---------|
| Maven | Build automation |
| Maven Wrapper | Consistent Maven version |

---

## Appendix A: Environment Variables

| Variable | Description | Required |
|----------|-------------|----------|
| `OPENAI_API_KEY` | OpenAI API authentication key | Yes |

---

## Appendix B: Extending the System

### Adding a New Agent

1. Create a new class extending `AbstractLegalAgent`
2. Implement `getAgentType()` and `getSystemPrompt()`
3. Add a new entry to `AgentType` enum
4. Register as a Spring `@Component`

```java
@Component
public class NewDomainAgent extends AbstractLegalAgent {

    private static final String SYSTEM_PROMPT = """
        You are a specialized agent for [domain]...
        """;

    public NewDomainAgent(ChatModel chatModel) {
        super(chatModel);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.NEW_DOMAIN;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }
}
```

### Adding a New Workflow

1. Create a new class in the `workflow` package
2. Inject required dependencies (`ChatModel`, agents)
3. Implement processing logic
4. Integrate with `AgentOrchestratorService`

---

*Document Version: 1.0*
*Last Updated: December 2024*