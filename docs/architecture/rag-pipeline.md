# RAG Pipeline Architecture

**Retrieval-Augmented Generation** — Vector-based document retrieval with pgvector for contextual LLM responses.

---

## Pipeline Overview

```mermaid
flowchart TD
    Start([Document Upload]) --> Validate[Document Validation]
    Validate --> Extract[PDF Text Extraction]
    Extract --> Chunk[Text Chunking]
    Chunk --> Embed[Generate Embeddings]
    Embed --> Store[(Vector Store<br/>PostgreSQL + pgvector)]
    
    Query([User Query]) --> QueryEmbed[Query Embedding]
    QueryEmbed --> Retrieve[Similarity Search]
    Store --> Retrieve
    
    Retrieve --> Context[Build Context Window]
    Context --> LLM[LLM Generation]
    LLM --> Response([Streaming Response])
    
    style Store fill:#4a90e2,color:#fff
    style LLM fill:#50c878,color:#fff
```

**Flow Summary**:
1. **Ingestion**: Upload → Validate → Extract → Chunk → Embed → Store
2. **Retrieval**: Query → Embed → Search → Build Context → Generate

---

## Component Details

### 1. Document Ingestion

#### DocumentUploadService.java

```java
public DocumentMetadata processDocument(MultipartFile file, Long sessionId) {
    // 1. Validation
    validateDocument(file);  // Size (<10MB), type (PDF), virus scan
    
    // 2. Storage
    String storagePath = fileStorageService.store(file, sessionId);
    
    // 3. PDF Extraction
    String extractedText = pdfExtractionService.extractText(file);
    
    // 4. Chunking
    List<String> chunks = chunkingService.chunkText(extractedText);
    
    // 5. Embedding + Storage
    for (int i = 0; i < chunks.size(); i++) {
        float[] embedding = embeddingService.generateEmbedding(chunks.get(i));
        
        VectorDocument vectorDoc = new VectorDocument();
        vectorDoc.setSessionId(sessionId);
        vectorDoc.setChunkIndex(i);
        vectorDoc.setContent(chunks.get(i));
        vectorDoc.setEmbedding(embedding);
        
        vectorDocumentRepository.save(vectorDoc);
    }
    
    return new DocumentMetadata(filename, chunks.size(), storagePath);
}
```

---

### 2. Text Chunking Strategy

#### ChunkingService.java

**Fixed-size chunking** with overlap to preserve context at chunk boundaries.

```java
@Value("${rag.chunking.size:1000}")
private int chunkSize;

@Value("${rag.chunking.overlap:200}")
private int overlapSize;

public List<String> chunkText(String text) {
    List<String> chunks = new ArrayList<>();
    int start = 0;
    
    while (start < text.length()) {
        int end = Math.min(start + chunkSize, text.length());
        
        // Adjust to sentence boundary if possible
        if (end < text.length()) {
            int sentenceEnd = findSentenceBoundary(text, end);
            if (sentenceEnd > start + (chunkSize / 2)) {
                end = sentenceEnd;
            }
        }
        
        chunks.add(text.substring(start, end).trim());
        start = end - overlapSize;  // Overlap for context preservation
    }
    
    return chunks;
}
```

**Configuration**:
| Property | Default | Purpose |
|----------|---------|---------|
| `rag.chunking.size` | 1000 | Characters per chunk |
| `rag.chunking.overlap` | 200 | Overlapping characters between chunks |

**Rationale**:
- **1000 chars** ≈ 250 tokens → fits comfortably in context window
- **200 char overlap** ensures concepts spanning boundaries aren't lost
- **Sentence boundary detection** prevents mid-sentence cuts

---

### 3. Embedding Generation

#### EmbeddingService.java

```java
public float[] generateEmbedding(String text) {
    EmbeddingRequest request = new EmbeddingRequest(
        List.of(text),
        EmbeddingOptionsBuilder.builder()
            .withModel("text-embedding-3-small")
            .build()
    );
    
    EmbeddingResponse response = embeddingClient.call(request);
    return response.getResult().getOutput();  // float[1536]
}
```

**Embedding Model**: OpenAI `text-embedding-3-small`
- **Dimensions**: 1536
- **Cost**: $0.02 / 1M tokens
- **Latency**: ~100ms per chunk
- **Max input**: 8191 tokens

**Batch Processing** (optimization):
```java
// Process multiple chunks in single API call
public List<float[]> generateEmbeddingsBatch(List<String> chunks) {
    EmbeddingRequest request = new EmbeddingRequest(chunks, options);
    EmbeddingResponse response = embeddingClient.call(request);
    
    return response.getResults().stream()
        .map(result -> result.getOutput())
        .collect(Collectors.toList());
}
```

---

### 4. Vector Storage (pgvector)

#### VectorDocument Entity

```java
@Entity
@Table(name = "vector_documents")
public class VectorDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "session_id")
    private Long sessionId;
    
    @Column(name = "chunk_index")
    private Integer chunkIndex;
    
    @Column(columnDefinition = "TEXT")
    private String content;
    
    @Column(columnDefinition = "vector(1536)")
    private float[] embedding;  // pgvector type
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
```

#### Vector Index Configuration

```sql
-- Create pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- Create HNSW index for fast similarity search
CREATE INDEX IF NOT EXISTS vector_documents_embedding_idx 
ON vector_documents 
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64);
```

**Index Parameters**:
- **HNSW** (Hierarchical Navigable Small World): Graph-based approximate nearest neighbor
- **m = 16**: Max connections per layer (higher = better recall, more memory)
- **ef_construction = 64**: Exploration factor during index build (higher = slower build, better quality)
- **vector_cosine_ops**: Cosine distance metric (1 - cosine_similarity)

**Distance Metric**: Cosine distance
- **Range**: 0 (identical) to 2 (opposite)
- **Formula**: `1 - (A · B) / (||A|| * ||B||)`
- **Best for**: Normalized embeddings (OpenAI embeddings are pre-normalized)

---

### 5. Similarity Search & Retrieval

#### VectorDocumentRepository.java

```java
@Query(value = """
    SELECT vd.*, 
           1 - (vd.embedding <=> CAST(:queryEmbedding AS vector)) AS similarity
    FROM vector_documents vd
    WHERE vd.session_id = :sessionId
    ORDER BY vd.embedding <=> CAST(:queryEmbedding AS vector)
    LIMIT :topK
    """, nativeQuery = true)
List<Object[]> findTopKSimilar(
    @Param("sessionId") Long sessionId,
    @Param("queryEmbedding") String queryEmbedding,
    @Param("topK") int topK
);
```

**Operators**:
- `<=>`: Cosine distance (returns distance value)
- `<->`: L2 distance (Euclidean)
- `<#>`: Inner product

**Top-K Retrieval**: Returns K most similar chunks based on distance threshold.

---

### 6. Context Building

#### ContextBuilderService.java

```java
@Value("${rag.retrieval.top-k:5}")
private int topK;

@Value("${rag.retrieval.similarity-threshold:0.7}")
private double similarityThreshold;

public String buildContext(String userQuery, Long sessionId) {
    // 1. Generate query embedding
    float[] queryEmbedding = embeddingService.generateEmbedding(userQuery);
    
    // 2. Retrieve top-K chunks
    List<Object[]> results = vectorDocumentRepository.findTopKSimilar(
        sessionId, 
        arrayToString(queryEmbedding), 
        topK
    );
    
    // 3. Filter by similarity threshold
    List<String> relevantChunks = results.stream()
        .filter(row -> (double) row[1] >= similarityThreshold)  // similarity >= 0.7
        .map(row -> (String) row[0])  // content
        .collect(Collectors.toList());
    
    // 4. Build context string
    StringBuilder context = new StringBuilder();
    context.append("Relevant document context:\n\n");
    
    for (int i = 0; i < relevantChunks.size(); i++) {
        context.append(String.format("[Context %d]\n%s\n\n", i + 1, relevantChunks.get(i)));
    }
    
    return context.toString();
}
```

**Configuration**:
| Property | Default | Purpose |
|----------|---------|---------|
| `rag.retrieval.top-k` | 5 | Number of chunks to retrieve |
| `rag.retrieval.similarity-threshold` | 0.7 | Minimum similarity score (0-1) |

**Context Size**: 5 chunks × 1000 chars = ~5000 chars (~1250 tokens)

---

### 7. Prompt Construction

#### AgentService.java (with RAG context)

```java
public Flux<String> chatWithContext(String userMessage, Long sessionId) {
    // 1. Build context from documents
    String documentContext = contextBuilderService.buildContext(userMessage, sessionId);
    
    // 2. Construct system prompt
    String systemPrompt = String.format("""
        You are a legal AI assistant. Use the following document context 
        to answer the user's question accurately.
        
        %s
        
        If the context doesn't contain relevant information, state that clearly.
        Always cite specific document sections when referencing context.
        """, documentContext);
    
    // 3. Execute LLM call with context
    return chatClient.prompt()
        .system(systemPrompt)
        .user(userMessage)
        .stream()
        .content();
}
```

---

## Memory Management Strategy

The system uses **multiple memory layers** to balance context relevance with token limits.

### Memory Budget Allocation

| Memory Type | Token Budget | TTL | Purpose |
|-------------|--------------|-----|---------|
| **Max Context** | 8000 | N/A | GPT-4 Turbo total limit |
| **Short-term Memory** | 3000 | 1 hour | Recent chat history (last 5-10 messages) |
| **Session Documents** | 2500 | Session end | RAG context from uploaded docs |
| **Episodic Memory** | 1500 | 24 hours | Key facts/decisions from conversation |
| **Long-term Memory** | 1000 | 30 days | User preferences, domain knowledge |

**Total Allocation**: 8000 tokens (leaving headroom for response generation)

### Memory Priority Logic

```java
public String buildMemoryContext(Long sessionId, String userQuery) {
    int remainingTokens = 8000;
    StringBuilder context = new StringBuilder();
    
    // Priority 1: RAG context (most relevant)
    String ragContext = buildContext(userQuery, sessionId);  // ~1250 tokens
    context.append(ragContext);
    remainingTokens -= estimateTokens(ragContext);
    
    // Priority 2: Recent chat history
    if (remainingTokens > 1000) {
        String chatHistory = chatMemoryService.getRecentMessages(sessionId, 5);
        context.append("\n\nRecent conversation:\n").append(chatHistory);
        remainingTokens -= estimateTokens(chatHistory);
    }
    
    // Priority 3: Episodic memory (if space remains)
    if (remainingTokens > 500) {
        String episodicMemory = episodicMemoryService.getKeyFacts(sessionId);
        context.append("\n\nKey facts:\n").append(episodicMemory);
    }
    
    return context.toString();
}
```

---

## RAG Configuration Reference

### application.yml

```yaml
rag:
  chunking:
    size: 1000           # Characters per chunk
    overlap: 200         # Overlap between chunks
  
  retrieval:
    top-k: 5             # Number of chunks to retrieve
    similarity-threshold: 0.7  # Minimum similarity (0-1)
  
  embedding:
    model: text-embedding-3-small
    batch-size: 100      # Chunks per API call
    dimensions: 1536
  
  memory:
    max-context-tokens: 8000
    short-term-tokens: 3000
    session-docs-tokens: 2500
    episodic-tokens: 1500
    long-term-tokens: 1000
```

---

## Performance Characteristics

### Ingestion Latency

| Operation | Time | Notes |
|-----------|------|-------|
| PDF upload | 100-500ms | Depends on file size |
| PDF extraction | 500ms-2s | Per 10 pages |
| Chunking | <100ms | 10,000 chars |
| Embedding generation | 100ms | Per chunk (API latency) |
| Vector storage | 50ms | Per chunk (DB insert) |

**Total for 50-page PDF**: ~10-15 seconds
- 50 pages → ~25,000 words → ~25 chunks
- 25 chunks × 100ms embedding = 2.5s
- Extraction + storage = 3s
- **Total**: ~5-6 seconds

### Retrieval Latency

| Operation | Time | Notes |
|-----------|------|-------|
| Query embedding | 100ms | OpenAI API call |
| Similarity search | 10-50ms | HNSW index lookup |
| Context building | <10ms | String concatenation |

**Total retrieval**: ~150ms (excluding LLM generation time)

### Index Performance

**Dataset**: 10,000 documents, 250,000 chunks

| Index Type | Build Time | Query Time | Recall |
|------------|------------|------------|--------|
| HNSW (m=16) | 5 minutes | 10-20ms | 95%+ |
| IVFFlat | 2 minutes | 50-100ms | 90%+ |
| Exact (no index) | N/A | 2-5s | 100% |

**Recommendation**: HNSW for production (best balance of speed and accuracy)

---

## Troubleshooting

### Issue: Low similarity scores (all < 0.5)

**Cause**: Query and document embeddings in different domains

**Solution**:
1. Check if documents were uploaded correctly
2. Verify embedding model consistency (same model for docs and queries)
3. Lower similarity threshold: `rag.retrieval.similarity-threshold=0.5`

### Issue: Irrelevant chunks retrieved

**Cause**: Chunking strategy loses context

**Solution**:
1. Increase chunk size: `rag.chunking.size=1500`
2. Increase overlap: `rag.chunking.overlap=300`
3. Implement semantic chunking (split by paragraphs/sections)

### Issue: Slow similarity search (> 500ms)

**Cause**: Missing or inefficient index

**Solution**:
1. Verify HNSW index exists:
   ```sql
   \d vector_documents
   -- Should show "hnsw" index on embedding column
   ```

2. Rebuild index with optimized parameters:
   ```sql
   DROP INDEX IF EXISTS vector_documents_embedding_idx;
   CREATE INDEX vector_documents_embedding_idx 
   ON vector_documents 
   USING hnsw (embedding vector_cosine_ops)
   WITH (m = 24, ef_construction = 128);  -- Higher quality
   ```

3. Increase maintenance work memory:
   ```sql
   SET maintenance_work_mem = '2GB';
   ```

### Issue: Out of memory during embedding generation

**Cause**: Processing too many chunks in single batch

**Solution**:
```java
// Reduce batch size
@Value("${rag.embedding.batch-size:50}")  // Default 100 → 50
private int batchSize;
```

---

## Related Documentation

- [System Overview](./overview.md) — Architecture context
- [Multi-Agent System](./multi-agent-system.md) — How agents use RAG context
- [Caching Layer](./caching-layer.md) — Embedding caching strategies
- [PDF Extraction](./pdf-extraction.md) — Text extraction pipeline details
- [Monitoring > Custom Metrics](../monitoring/custom-metrics.md) — RAG performance metrics
