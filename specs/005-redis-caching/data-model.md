# Data Model: Redis Caching Layer

**Feature**: 005-redis-caching
**Date**: 2026-02-04

## Cache Key Structure

### Key Naming Convention

All cache keys follow the hierarchical pattern:
```
{prefix}:{type}:{identifier}:{optional-hash}
```

Where:
- `prefix` = `legal-ai` (application namespace)
- `type` = cache category (session, chat, analysis, etc.)
- `identifier` = unique entity reference (userId, documentId, etc.)
- `hash` = optional content hash for deduplication

### Cache Namespaces

| Namespace | Key Pattern | Description |
|-----------|-------------|-------------|
| `session` | `legal-ai:session:{sessionId}` | HTTP session data |
| `chat` | `legal-ai:chat:{userId}:{sessionId}:{messageHash}` | Chat response cache |
| `analysis` | `legal-ai:analysis:{documentId}:{analysisType}` | Contract analysis results |
| `embedding` | `legal-ai:embedding:{documentId}:{chunkIndex}` | Vector embeddings |
| `query` | `legal-ai:query:{queryHash}` | Common legal query responses |
| `document` | `legal-ai:document:{documentId}:metadata` | Document metadata |
| `lock` | `legal-ai:lock:{resourceKey}` | Distributed locks |

## Cache Entry Structures

### 1. Session State

**Key**: `legal-ai:session:{sessionId}`
**TTL**: 30 minutes (matches session timeout)

```json
{
  "sessionId": "abc123",
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "username": "admin",
  "roles": ["USER", "ADMIN"],
  "createdAt": "2026-02-04T10:00:00Z",
  "lastAccessedAt": "2026-02-04T10:15:00Z",
  "attributes": {
    "uploadedDocuments": ["doc1", "doc2"],
    "activeAnalysisJobs": ["job1"],
    "conversationContext": "..."
  }
}
```

### 2. Chat Response Cache

**Key**: `legal-ai:chat:{userId}:{sessionId}:{messageHash}`
**TTL**: 24 hours

```json
{
  "messageHash": "sha256:abcdef123456",
  "originalMessage": "What is a liability clause?",
  "response": "A liability clause is a contractual provision that...",
  "agentType": "GENERAL_LEGAL",
  "tokensUsed": 450,
  "cachedAt": "2026-02-04T10:00:00Z",
  "hitCount": 15
}
```

**Hash Calculation**:
```java
String messageHash = DigestUtils.sha256Hex(
    userId + ":" + sessionId + ":" + normalizedMessage.toLowerCase()
);
```

### 3. Contract Analysis Results

**Key**: `legal-ai:analysis:{documentId}:{analysisType}`
**TTL**: 7 days

```json
{
  "documentId": "doc-uuid-123",
  "analysisType": "FULL",
  "cachedAt": "2026-02-04T10:00:00Z",
  "result": {
    "clauses": [
      {
        "id": "clause-1",
        "type": "TERMINATION",
        "text": "...",
        "startPosition": 1234,
        "endPosition": 1567,
        "confidence": 0.95
      }
    ],
    "riskAssessment": {
      "overallScore": 65,
      "severity": "MEDIUM",
      "clauseRisks": [...],
      "missingProtections": [...]
    },
    "metadata": {
      "parties": [...],
      "effectiveDate": "2026-01-01",
      "expirationDate": "2027-01-01"
    },
    "insight": {
      "executiveSummary": "...",
      "findings": [...],
      "recommendations": [...]
    }
  },
  "computationTimeMs": 45000
}
```

### 4. Vector Embedding Cache

**Key**: `legal-ai:embedding:{documentId}:{chunkIndex}`
**TTL**: 30 days

```json
{
  "documentId": "doc-uuid-123",
  "chunkIndex": 0,
  "chunkText": "First 1000 characters of chunk...",
  "embedding": [0.123, -0.456, 0.789, ...],  // 1536 dimensions
  "embeddingModel": "text-embedding-3-small",
  "cachedAt": "2026-02-04T10:00:00Z"
}
```

### 5. Common Query Cache

**Key**: `legal-ai:query:{queryHash}`
**TTL**: 24 hours

```json
{
  "queryHash": "sha256:query123",
  "normalizedQuery": "what is force majeure",
  "response": "Force majeure is a contractual clause that...",
  "category": "LEGAL_DEFINITION",
  "cachedAt": "2026-02-04T10:00:00Z",
  "hitCount": 247,
  "lastHitAt": "2026-02-04T14:30:00Z"
}
```

### 6. Document Metadata Cache

**Key**: `legal-ai:document:{documentId}:metadata`
**TTL**: 7 days

```json
{
  "documentId": "doc-uuid-123",
  "filename": "contract.pdf",
  "contentType": "application/pdf",
  "fileSize": 1048576,
  "pageCount": 25,
  "uploadedAt": "2026-02-04T10:00:00Z",
  "uploadedBy": "user-uuid",
  "sessionId": "session-123",
  "extractedTextLength": 45000,
  "chunkCount": 45
}
```

### 7. Distributed Lock

**Key**: `legal-ai:lock:{resourceKey}`
**TTL**: 30 seconds (auto-release)

```json
{
  "lockId": "uuid-lock-123",
  "acquiredBy": "instance-1",
  "acquiredAt": "2026-02-04T10:00:00Z",
  "expiresAt": "2026-02-04T10:00:30Z",
  "resourceType": "ANALYSIS",
  "resourceId": "doc-uuid-123"
}
```

## Cache Invalidation Rules

### Trigger-Based Invalidation

| Trigger Event | Cache Keys to Invalidate |
|---------------|--------------------------|
| Document uploaded | N/A (no existing cache) |
| Document deleted | `analysis:{docId}:*`, `embedding:{docId}:*`, `document:{docId}:*` |
| Document updated | `analysis:{docId}:*`, `embedding:{docId}:*`, `document:{docId}:*` |
| User logout | `session:{sessionId}` |
| Session timeout | `session:{sessionId}` (auto-expire) |
| Analysis re-run | `analysis:{docId}:{type}` |

### Invalidation Patterns

```java
// Single key invalidation
cacheService.evict("analysis", documentId + ":FULL");

// Pattern-based invalidation
cacheService.evictByPattern("analysis:" + documentId + ":*");

// Namespace flush (admin operation)
cacheService.clearNamespace("chat");
```

## Java Classes

### CacheNames.java

```java
public final class CacheNames {
    public static final String SESSION = "session";
    public static final String CHAT = "chat";
    public static final String ANALYSIS = "analysis";
    public static final String EMBEDDING = "embedding";
    public static final String QUERY = "query";
    public static final String DOCUMENT = "document";

    private CacheNames() {}
}
```

### CacheEntry.java (Base Record)

```java
public record CacheEntry<T>(
    String key,
    T value,
    Instant cachedAt,
    long hitCount
) {}
```

### ChatCacheEntry.java

```java
public record ChatCacheEntry(
    String messageHash,
    String originalMessage,
    String response,
    String agentType,
    int tokensUsed,
    Instant cachedAt,
    long hitCount
) implements Serializable {}
```

### AnalysisCacheEntry.java

```java
public record AnalysisCacheEntry(
    String documentId,
    String analysisType,
    Instant cachedAt,
    AnalysisResult result,
    long computationTimeMs
) implements Serializable {}
```

## Memory Estimation

| Cache Type | Avg Entry Size | Max Entries | Est. Memory |
|------------|----------------|-------------|-------------|
| Session | 2 KB | 1,000 | 2 MB |
| Chat | 5 KB | 50,000 | 250 MB |
| Analysis | 50 KB | 5,000 | 250 MB |
| Embedding | 8 KB | 100,000 | 800 MB |
| Query | 3 KB | 10,000 | 30 MB |
| Document | 1 KB | 10,000 | 10 MB |
| **Total** | | | **~1.5 GB** |

**Recommendation**: 2 GB Redis for development, 4-8 GB for production with growth headroom.
