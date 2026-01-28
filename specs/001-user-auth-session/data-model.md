# Data Model: User Authentication & Session Management

**Feature**: 001-user-auth-session
**Date**: January 20, 2026
**Purpose**: Define entities, relationships, and database schema for authentication feature

---

## Entity Relationship Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           DATA MODEL OVERVIEW                                │
└─────────────────────────────────────────────────────────────────────────────┘

┌──────────────────┐         ┌──────────────────────┐
│     app_users    │         │    chat_messages     │
├──────────────────┤         ├──────────────────────┤
│ id (PK, UUID)    │◄───────┐│ id (PK)              │
│ username         │        ││ session_id           │
│ password_hash    │        │├ user_id (FK) ────────┤ NEW
│ enabled          │        ││ role                 │
│ created_at       │        ││ content              │
│ last_login_at    │        ││ created_at           │
└──────────────────┘        │└──────────────────────┘
         │                  │
         │                  │
         │ 1:N              │ 1:N
         │                  │
         ▼                  │
┌──────────────────────┐    │
│  session_documents   │    │
│     (in-memory)      │    │
├──────────────────────┤    │
│ id (UUID)            │    │
│ session_id           │────┘
│ user_id ─────────────┤ NEW
│ original_file_name   │
│ content_type         │
│ file_size            │
│ extracted_text       │
│ status               │
│ uploaded_at          │
└──────────────────────┘
```

---

## Entities

### 1. User (NEW)

Represents an authenticated user of the Legal AI Assistant system.

**Table Name**: `app_users`

| Field | Type | Constraints | Description |
|-------|------|-------------|-------------|
| id | UUID | PK, NOT NULL, DEFAULT gen_random_uuid() | Unique user identifier |
| username | VARCHAR(50) | NOT NULL, UNIQUE | Login username |
| password_hash | VARCHAR(255) | NOT NULL | BCrypt hashed password |
| enabled | BOOLEAN | DEFAULT TRUE | Account active status |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP | Account creation time |
| last_login_at | TIMESTAMP | NULL | Last successful login time |

**Indexes**:
- Primary key on `id`
- Unique index on `username` (for login lookups)

**JPA Entity**:
```java
@Entity
@Table(name = "app_users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    
    @Column(nullable = false, unique = true, length = 50)
    private String username;
    
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    
    @Column(nullable = false)
    private boolean enabled = true;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;
}
```

---

### 2. ChatMessage (MODIFY)

Add user ownership to persist chat history per user.

**Existing Table**: `chat_messages`

| Field | Type | Change | Description |
|-------|------|--------|-------------|
| user_id | UUID | **NEW** | FK to app_users.id (nullable for migration) |

**Migration Strategy**:
- Add `user_id` column as nullable
- Existing messages remain with NULL user_id
- New messages require user_id

**JPA Entity Change**:
```java
@Entity
@Table(name = "chat_messages")
public class ChatMessage {
    // ... existing fields ...
    
    @Column(name = "user_id")
    private UUID userId;  // NEW: nullable for backward compatibility
}
```

---

### 3. SessionDocument (MODIFY)

Add user ownership to session-scoped documents (in-memory storage).

**Existing Class**: `SessionDocument` (not persisted)

| Field | Type | Change | Description |
|-------|------|--------|-------------|
| userId | String | **NEW** | User ID who uploaded the document |

**Java Class Change**:
```java
public class SessionDocument {
    // ... existing fields ...
    
    private String userId;  // NEW: owner of the document
    
    public SessionDocument(String sessionId, String userId, String originalFileName, 
                          String contentType, long fileSize) {
        this();
        this.sessionId = sessionId;
        this.userId = userId;  // NEW
        this.originalFileName = originalFileName;
        this.contentType = contentType;
        this.fileSize = fileSize;
    }
}
```

---

### 4. SessionDocumentChunk (MODIFY)

Inherits user context from parent SessionDocument.

**Existing Class**: `SessionDocumentChunk` (not persisted)

| Field | Type | Change | Description |
|-------|------|--------|-------------|
| userId | String | **NEW** | User ID (derived from parent document) |

---

## Database Schema Changes

### New Table: app_users

```sql
-- Create users table
CREATE TABLE IF NOT EXISTS app_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP
);

-- Index for username lookups
CREATE INDEX IF NOT EXISTS idx_app_users_username ON app_users(username);

-- Insert default MVP user (password: legal-ai-2024)
-- BCrypt hash generated with strength 10
INSERT INTO app_users (username, password_hash, enabled, created_at)
VALUES (
    'admin',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    TRUE,
    CURRENT_TIMESTAMP
) ON CONFLICT (username) DO NOTHING;
```

### Modify Table: chat_messages

```sql
-- Add user_id column to existing chat_messages table
ALTER TABLE chat_messages 
ADD COLUMN IF NOT EXISTS user_id UUID REFERENCES app_users(id);

-- Index for user-based queries
CREATE INDEX IF NOT EXISTS idx_chat_messages_user_id ON chat_messages(user_id);

-- Composite index for user + session queries
CREATE INDEX IF NOT EXISTS idx_chat_messages_user_session 
ON chat_messages(user_id, session_id);
```

---

## Session ID Convention

To maintain backward compatibility while adding user isolation, session IDs will follow a composite pattern:

**Format**: `{userId}:{browserSessionId}`

**Examples**:
- Before: `session-1768382594609-tlg13k01p`
- After: `550e8400-e29b-41d4-a716-446655440000:session-1768382594609-tlg13k01p`

**Utilities**:
```java
public class SessionIdUtils {
    public static String buildUserSessionId(UUID userId, String browserSessionId) {
        return userId.toString() + ":" + browserSessionId;
    }
    
    public static UUID extractUserId(String compositeSessionId) {
        String[] parts = compositeSessionId.split(":", 2);
        return parts.length == 2 ? UUID.fromString(parts[0]) : null;
    }
    
    public static String extractBrowserSessionId(String compositeSessionId) {
        String[] parts = compositeSessionId.split(":", 2);
        return parts.length == 2 ? parts[1] : compositeSessionId;
    }
}
```

---

## Data Isolation Rules

### Chat Memory Isolation

The `PostgresChatMemory` service must be modified to:
1. Accept user context when storing/retrieving messages
2. Filter queries by user_id when fetching history
3. Store user_id with each new message

### Document Store Isolation

The `SessionDocumentStore` service must be modified to:
1. Store userId with each document
2. Filter `getDocuments()` by userId
3. Filter `getChunks()` by userId
4. Validate userId ownership before document operations

### RAG Retrieval Isolation

The `SessionDocumentRetrievalService` must:
1. Include userId in vector store queries
2. Only return chunks belonging to the authenticated user
3. Pass userId through to embedding queries

---

## Validation Rules

### User Entity

| Field | Validation |
|-------|------------|
| username | Required, 3-50 chars, alphanumeric + underscore |
| password | Required, min 8 chars (before hashing) |
| enabled | Required, boolean |

### State Transitions

**User Account States**:
```
[Created] → [Enabled] → [Disabled] → [Enabled]
                ↓
           [Deleted] (soft delete: enabled=false)
```

**Session States**:
```
[Anonymous] → [Authenticated] → [Expired/Logged Out] → [Authenticated]
```

---

## Summary

| Entity | Change Type | Key Additions |
|--------|-------------|---------------|
| User | NEW | Full entity with auth fields |
| ChatMessage | MODIFY | Add user_id FK |
| SessionDocument | MODIFY | Add userId field |
| SessionDocumentChunk | MODIFY | Add userId field |

**Database Migration Files**:
1. `docker/postgres/init.sql` - Add app_users table and default user
2. Application startup - Add user_id column to chat_messages (JPA auto-DDL)
