# API Reference

**Complete REST API reference** — All 35 endpoints with request/response formats and curl examples.

---

## Base URL

- **Local Development**: `http://localhost:8080`
- **Production**: `https://legal-ai.example.com`

---

## Authentication

All endpoints except `/api/auth/login` and `/api/auth/token` require authentication.

**Include token in requests**:
```bash
# Session-based (cookie)
curl -b cookies.txt ...

# JWT token
curl -H "Authorization: Bearer YOUR_TOKEN" ...
```

See [Authentication Guide](./authentication.md) for details.

---

## Response Format

### Success Response

```json
{
  "data": { ... },
  "timestamp": "2026-02-08T10:30:00Z"
}
```

### Error Response

```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed: 'message' is required",
  "path": "/api/chat",
  "details": {
    "field": "message",
    "rejectedValue": null,
    "reason": "must not be blank"
  }
}
```

---

## Common Error Codes

| Status | Error | Description |
|--------|-------|-------------|
| 400 | Bad Request | Invalid request body or parameters |
| 401 | Unauthorized | Missing or invalid authentication |
| 403 | Forbidden | Insufficient permissions |
| 404 | Not Found | Resource does not exist |
| 409 | Conflict | Resource conflict (e.g., duplicate username) |
| 413 | Payload Too Large | File size exceeds 10MB limit |
| 429 | Too Many Requests | Rate limit exceeded (5 requests per 15 minutes) |
| 500 | Internal Server Error | Server error |
| 503 | Service Unavailable | External service (LLM provider) unavailable |

---

# Endpoints by Controller

## ChatController

### 1. POST /api/chat

**Stream chat completion** with multi-agent routing

**Auth**: Authenticated  
**Role**: ROLE_USER  
**Rate Limit**: 5 requests per 15 minutes

**Request Body**:
```json
{
  "message": "What is force majeure in contract law?",
  "sessionId": 1
}
```

**Parameters**:
- `message` (string, required): User question
- `sessionId` (integer, required): Session ID for document context

**Response**: Server-Sent Events (SSE) stream

```
data: {"chunk": "Force", "agentType": "GENERAL_LEGAL"}
data: {"chunk": " majeure", "agentType": "GENERAL_LEGAL"}
data: {"chunk": " is", "agentType": "GENERAL_LEGAL"}
...
data: {"chunk": "[DONE]", "complete": true, "cached": false}
```

**curl Example**:
```bash
curl -N -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "message": "What is force majeure?",
    "sessionId": 1
  }'
```

**Errors**:
- `400`: Missing message or sessionId
- `404`: Session not found
- `429`: Rate limit exceeded (5 requests per 15 minutes)
- `503`: LLM provider unavailable

---

### 2. GET /api/chat/history

**Get chat history** for a session

**Auth**: Authenticated  
**Role**: ROLE_USER

**Query Parameters**:
- `sessionId` (integer, required): Session ID
- `limit` (integer, optional): Max messages (default: 50)

**Response**:
```json
{
  "messages": [
    {
      "id": 1,
      "role": "user",
      "content": "What is force majeure?",
      "timestamp": "2026-02-08T10:30:00Z"
    },
    {
      "id": 2,
      "role": "assistant",
      "content": "Force majeure is a contract clause...",
      "agentType": "GENERAL_LEGAL",
      "cached": false,
      "timestamp": "2026-02-08T10:30:05Z"
    }
  ],
  "total": 2
}
```

**curl Example**:
```bash
curl -X GET "http://localhost:8080/api/chat/history?sessionId=1&limit=50" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

**Errors**:
- `400`: Missing sessionId
- `404`: Session not found

---

### 3. DELETE /api/chat/clear

**Clear chat history** for a session

**Auth**: Authenticated  
**Role**: ROLE_USER

**Query Parameters**:
- `sessionId` (integer, required): Session ID

**Response**:
```json
{
  "message": "Chat history cleared",
  "sessionId": 1,
  "deletedCount": 15
}
```

**curl Example**:
```bash
curl -X DELETE "http://localhost:8080/api/chat/clear?sessionId=1" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

**Errors**:
- `400`: Missing sessionId
- `404`: Session not found

---

## AuthController

### 4. POST /api/auth/login

**Authenticate user** with session-based auth

**Auth**: None (public)

**Request Body** (form-urlencoded):
```
username=john.doe@example.com&password=securePassword123
```

**Response**: Redirect to `/dashboard` with JSESSIONID cookie

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=john.doe@example.com&password=securePassword123" \
  -c cookies.txt \
  -v
```

**Errors**:
- `401`: Invalid credentials
- `423`: Account locked after multiple failed attempts
- `429`: Rate limit exceeded (5 attempts per 5 minutes)

---

### 5. POST /api/auth/logout

**Logout user** and invalidate session

**Auth**: Authenticated

**Response**:
```json
{
  "message": "Logged out successfully"
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

### 6. POST /api/auth/token

**Obtain JWT token** for API authentication

**Auth**: None (public)

**Request Body**:
```json
{
  "username": "john.doe@example.com",
  "password": "securePassword123"
}
```

**Response**:
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "expiresIn": 3600,
  "tokenType": "Bearer"
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{
    "username": "john.doe@example.com",
    "password": "securePassword123"
  }'
```

**Errors**:
- `401`: Invalid credentials
- `423`: Account locked
- `429`: Rate limit exceeded

---

### 7. GET /api/auth/me

**Get current user** information

**Auth**: Authenticated  
**Role**: ROLE_USER

**Response**:
```json
{
  "id": 1,
  "username": "john.doe@example.com",
  "email": "john.doe@example.com",
  "roles": ["ROLE_USER"],
  "createdAt": "2026-01-15T10:00:00Z"
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

## ContractAnalysisController

### 8. POST /api/contracts/analyze

**Analyze contract** for clauses and obligations

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId": 123,
  "analysisType": "FULL"
}
```

**Parameters**:
- `documentId` (integer, required): Document ID from session documents
- `analysisType` (string, optional): FULL, CLAUSES_ONLY, OBLIGATIONS_ONLY (default: FULL)

**Response**:
```json
{
  "documentId": 123,
  "analysisType": "FULL",
  "clauses": [
    {
      "type": "PAYMENT_TERMS",
      "content": "Payment shall be made within 30 days...",
      "riskLevel": "LOW",
      "pageNumber": 3
    },
    {
      "type": "TERMINATION",
      "content": "Either party may terminate with 60 days notice...",
      "riskLevel": "MEDIUM",
      "pageNumber": 5
    }
  ],
  "obligations": [
    {
      "party": "CONTRACTOR",
      "obligation": "Complete work by December 31, 2026",
      "deadline": "2026-12-31",
      "priority": "HIGH"
    }
  ],
  "summary": "Standard service agreement with moderate risk profile...",
  "processingTime": 12.5
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/analyze \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "documentId": 123,
    "analysisType": "FULL"
  }'
```

**Errors**:
- `404`: Document not found
- `400`: Invalid analysisType

---

### 9. GET /api/contracts/clauses

**Extract specific clause types** from contract

**Auth**: Authenticated  
**Role**: ROLE_USER

**Query Parameters**:
- `documentId` (integer, required): Document ID
- `clauseType` (string, optional): PAYMENT_TERMS, TERMINATION, INDEMNITY, LIABILITY, CONFIDENTIALITY, FORCE_MAJEURE

**Response**:
```json
{
  "documentId": 123,
  "clauseType": "PAYMENT_TERMS",
  "clauses": [
    {
      "type": "PAYMENT_TERMS",
      "content": "Payment shall be made within 30 days...",
      "riskLevel": "LOW",
      "pageNumber": 3,
      "confidence": 0.95
    }
  ],
  "total": 1
}
```

**curl Example**:
```bash
curl -X GET "http://localhost:8080/api/contracts/clauses?documentId=123&clauseType=PAYMENT_TERMS" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

### 10. POST /api/contracts/compare

**Compare two contracts** for differences

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId1": 123,
  "documentId2": 124
}
```

**Response**:
```json
{
  "documentId1": 123,
  "documentId2": 124,
  "differences": [
    {
      "category": "PAYMENT_TERMS",
      "document1": "Payment within 30 days",
      "document2": "Payment within 45 days",
      "severity": "MEDIUM"
    },
    {
      "category": "LIABILITY_CAP",
      "document1": "$1,000,000",
      "document2": "$500,000",
      "severity": "HIGH"
    }
  ],
  "similaritySco re": 0.78,
  "summary": "Documents differ primarily in payment terms and liability caps..."
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/compare \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "documentId1": 123,
    "documentId2": 124
  }'
```

---

### 11. POST /api/contracts/obligations

**Extract obligations** and deadlines from contract

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId": 123,
  "partyFilter": "CONTRACTOR"
}
```

**Parameters**:
- `documentId` (integer, required): Document ID
- `partyFilter` (string, optional): Filter by party (CONTRACTOR, CLIENT, ALL)

**Response**:
```json
{
  "documentId": 123,
  "obligations": [
    {
      "party": "CONTRACTOR",
      "obligation": "Complete work by December 31, 2026",
      "deadline": "2026-12-31",
      "priority": "HIGH",
      "pageNumber": 2
    },
    {
      "party": "CONTRACTOR",
      "obligation": "Provide weekly progress reports",
      "deadline": "RECURRING",
      "priority": "MEDIUM",
      "pageNumber": 4
    }
  ],
  "total": 2
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/obligations \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "documentId": 123,
    "partyFilter": "CONTRACTOR"
  }'
```

---

### 12. POST /api/contracts/risks

**Assess legal risks** in contract

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId": 123
}
```

**Response**:
```json
{
  "documentId": 123,
  "overallRisk": "MEDIUM",
  "risks": [
    {
      "category": "INDEMNITY",
      "description": "Broad indemnification clause with unlimited liability",
      "severity": "HIGH",
      "recommendation": "Negotiate liability cap of $1M",
      "pageNumber": 7
    },
    {
      "category": "TERMINATION",
      "description": "Termination clause favors counterparty",
      "severity": "MEDIUM",
      "recommendation": "Add mutual termination rights",
      "pageNumber": 5
    }
  ],
  "total": 2
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/risks \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{"documentId": 123}'
```

---

### 13. POST /api/contracts/summarize

**Generate contract summary**

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId": 123,
  "summaryLength": "MEDIUM"
}
```

**Parameters**:
- `documentId` (integer, required): Document ID
- `summaryLength` (string, optional): SHORT (1 paragraph), MEDIUM (3 paragraphs), LONG (full analysis)

**Response**:
```json
{
  "documentId": 123,
  "summaryLength": "MEDIUM",
  "summary": "This is a standard service agreement between Acme Corp (Client) and TechServices Inc (Contractor) for software development services...\n\nKey terms include: 6-month project duration, $150,000 fixed fee, payment in 3 milestones, IP ownership transfers to client upon final payment...\n\nNotable risks: Broad indemnification clause, 60-day termination notice, no liability cap. Overall risk assessment: MEDIUM.",
  "keyPoints": [
    "6-month fixed-price project",
    "Payment in 3 milestones",
    "IP transfers to client",
    "No liability cap"
  ],
  "parties": [
    {"name": "Acme Corp", "role": "CLIENT"},
    {"name": "TechServices Inc", "role": "CONTRACTOR"}
  ]
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/summarize \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "documentId": 123,
    "summaryLength": "MEDIUM"
  }'
```

---

### 14. POST /api/contracts/suggest-edits

**Suggest contract improvements**

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "documentId": 123,
  "perspective": "CLIENT"
}
```

**Parameters**:
- `documentId` (integer, required): Document ID
- `perspective` (string, required): CLIENT or CONTRACTOR

**Response**:
```json
{
  "documentId": 123,
  "perspective": "CLIENT",
  "suggestions": [
    {
      "section": "Indemnification",
      "currentText": "Contractor shall indemnify Client for all claims...",
      "suggestedText": "Contractor shall indemnify Client for claims arising from Contractor's negligence, up to $1,000,000...",
      "rationale": "Limits indemnification scope and adds liability cap",
      "priority": "HIGH",
      "pageNumber": 7
    },
    {
      "section": "Payment Terms",
      "currentText": "Payment within 30 days",
      "suggestedText": "Payment within 45 days, with 2% early payment discount if paid within 15 days",
      "rationale": "Provides flexibility and incentive for early payment",
      "priority": "MEDIUM",
      "pageNumber": 3
    }
  ],
  "total": 2
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/suggest-edits \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "documentId": 123,
    "perspective": "CLIENT"
  }'
```

---

### 15. POST /api/contracts/draft-clause

**Draft specific contract clause**

**Auth**: Authenticated  
**Role**: ROLE_USER

**Request Body**:
```json
{
  "clauseType": "FORCE_MAJEURE",
  "jurisdiction": "California",
  "customRequirements": "Include pandemic as force majeure event"
}
```

**Parameters**:
- `clauseType` (string, required): FORCE_MAJEURE, INDEMNITY, CONFIDENTIALITY, TERMINATION, PAYMENT_TERMS, LIABILITY
- `jurisdiction` (string, optional): State/country for legal compliance
- `customRequirements` (string, optional): Specific requirements

**Response**:
```json
{
  "clauseType": "FORCE_MAJEURE",
  "jurisdiction": "California",
  "draftedClause": "**Force Majeure**\n\nNeither party shall be liable for any failure or delay in performance under this Agreement due to causes beyond its reasonable control, including but not limited to: acts of God, war, terrorism, civil unrest, labor disputes, pandemic, epidemic, government action, natural disasters, or failures of telecommunications or internet services (\"Force Majeure Event\").\n\nUpon occurrence of a Force Majeure Event, the affected party shall:\n1. Promptly notify the other party in writing within 5 business days\n2. Use reasonable efforts to mitigate the effects\n3. Resume performance as soon as reasonably practicable\n\nIf a Force Majeure Event continues for more than 60 consecutive days, either party may terminate this Agreement upon written notice without liability.\n\nThis clause complies with California law and incorporates pandemic/epidemic as qualifying events.",
  "alternativeVersions": [
    "Shorter version (2 paragraphs)...",
    "More detailed version (5 paragraphs)..."
  ],
  "legalNotes": [
    "California courts generally enforce force majeure clauses when events are specifically enumerated",
    "Consider adding notice period requirements (included above)",
    "Pandemic coverage is not automatic - must be explicitly stated (included)"
  ]
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/contracts/draft-clause \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "clauseType": "FORCE_MAJEURE",
    "jurisdiction": "California",
    "customRequirements": "Include pandemic as force majeure event"
  }'
```

---

## SessionDocumentController

### 16. POST /api/documents/upload

**Upload document** to session

**Auth**: Authenticated  
**Role**: ROLE_USER  
**Rate Limit**: 10 requests per hour

**Request**: Multipart form data

**Parameters**:
- `file` (file, required): PDF document (max 10MB)
- `sessionId` (integer, required): Session ID
- `description` (string, optional): Document description

**Response**:
```json
{
  "id": 123,
  "filename": "contract.pdf",
  "originalFilename": "Service Agreement 2026.pdf",
  "fileSize": 245678,
  "mimeType": "application/pdf",
  "sessionId": 1,
  "description": "Service agreement with Acme Corp",
  "uploadedAt": "2026-02-08T10:30:00Z",
  "processingStatus": "COMPLETED",
  "extractedText": "This agreement is made...",
  "pageCount": 12,
  "wordCount": 3450,
  "extractionStrategy": "HYBRID",
  "extractionTime": 0.5
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/documents/upload \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -F "file=@/path/to/contract.pdf" \
  -F "sessionId=1" \
  -F "description=Service agreement with Acme Corp"
```

**Errors**:
- `400`: No file provided, or invalid file type (must be PDF)
- `413`: File size exceeds 10MB limit
- `404`: Session not found
- `409`: Document limit exceeded (max 10 per session)
- `429`: Rate limit exceeded (10 uploads per hour)

---

### 17. GET /api/documents

**List documents** in session

**Auth**: Authenticated  
**Role**: ROLE_USER

**Query Parameters**:
- `sessionId` (integer, required): Session ID

**Response**:
```json
{
  "documents": [
    {
      "id": 123,
      "filename": "contract.pdf",
      "originalFilename": "Service Agreement 2026.pdf",
      "fileSize": 245678,
      "mimeType": "application/pdf",
      "description": "Service agreement with Acme Corp",
      "uploadedAt": "2026-02-08T10:30:00Z",
      "pageCount": 12,
      "wordCount": 3450
    },
    {
      "id": 124,
      "filename": "nda.pdf",
      "originalFilename": "NDA Template.pdf",
      "fileSize": 89012,
      "mimeType": "application/pdf",
      "description": null,
      "uploadedAt": "2026-02-08T11:00:00Z",
      "pageCount": 3,
      "wordCount": 850
    }
  ],
  "total": 2
}
```

**curl Example**:
```bash
curl -X GET "http://localhost:8080/api/documents?sessionId=1" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

### 18. GET /api/documents/{id}

**Get document details** by ID

**Auth**: Authenticated  
**Role**: ROLE_USER

**Path Parameters**:
- `id` (integer, required): Document ID

**Response**:
```json
{
  "id": 123,
  "filename": "contract.pdf",
  "originalFilename": "Service Agreement 2026.pdf",
  "fileSize": 245678,
  "mimeType": "application/pdf",
  "sessionId": 1,
  "description": "Service agreement with Acme Corp",
  "uploadedAt": "2026-02-08T10:30:00Z",
  "processingStatus": "COMPLETED",
  "extractedText": "Full extracted text...",
  "metadata": {
    "title": "Service Agreement",
    "author": "Acme Corp Legal",
    "subject": "Software Development Services",
    "keywords": ["contract", "software", "services"],
    "createdDate": "2026-01-15",
    "modifiedDate": "2026-02-01",
    "pageCount": 12,
    "pdfVersion": "1.7",
    "encrypted": false
  },
  "pageCount": 12,
  "wordCount": 3450,
  "extractionStrategy": "HYBRID",
  "extractionTime": 0.5
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/api/documents/123 \
  -H "Authorization: Bearer YOUR_TOKEN"
```

**Errors**:
- `404`: Document not found
- `403`: Document belongs to different user

---

### 19. DELETE /api/documents/{id}

**Delete document** from session

**Auth**: Authenticated  
**Role**: ROLE_USER

**Path Parameters**:
- `id` (integer, required): Document ID

**Response**:
```json
{
  "message": "Document deleted successfully",
  "documentId": 123
}
```

**curl Example**:
```bash
curl -X DELETE http://localhost:8080/api/documents/123 \
  -H "Authorization: Bearer YOUR_TOKEN"
```

**Errors**:
- `404`: Document not found
- `403`: Document belongs to different user

---

## AdminDocumentController

**All endpoints require ROLE_ADMIN**

### 20. GET /api/admin/documents

**List all documents** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Query Parameters**:
- `page` (integer, optional): Page number (default: 0)
- `size` (integer, optional): Page size (default: 20)
- `sort` (string, optional): Sort field (uploadedAt, fileSize, pageCount)

**Response**:
```json
{
  "documents": [
    {
      "id": 123,
      "filename": "contract.pdf",
      "originalFilename": "Service Agreement 2026.pdf",
      "fileSize": 245678,
      "uploadedBy": "john.doe@example.com",
      "sessionId": 1,
      "uploadedAt": "2026-02-08T10:30:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "total": 156,
  "totalPages": 8
}
```

**curl Example**:
```bash
curl -X GET "http://localhost:8080/api/admin/documents?page=0&size=20&sort=uploadedAt" \
  -H "Authorization: Bearer ADMIN_TOKEN"
```

---

### 21. GET /api/admin/documents/{id}

**Get any document** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Response**: Same as [GET /api/documents/{id}](#18-get-apidocumentsid)

---

### 22. DELETE /api/admin/documents/{id}

**Delete any document** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Response**: Same as [DELETE /api/documents/{id}](#19-delete-apidocumentsid)

---

### 23. GET /api/admin/documents/stats

**Get document statistics** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Response**:
```json
{
  "totalDocuments": 1567,
  "totalSessions": 432,
  "totalUsers": 89,
  "totalStorageBytes": 5432187650,
  "totalStorageGB": 5.06,
  "averageDocumentsPerSession": 3.6,
  "documentsByType": {
    "application/pdf": 1567
  },
  "documentsLast24Hours": 45,
  "documentsLast7Days": 234,
  "documentsLast30Days": 892,
  "topUsers": [
    {
      "username": "john.doe@example.com",
      "documentCount": 127
    },
    {
      "username": "jane.smith@example.com",
      "documentCount": 98
    }
  ]
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/api/admin/documents/stats \
  -H "Authorization: Bearer ADMIN_TOKEN"
```

---

### 24. POST /api/admin/documents/cleanup

**Cleanup old documents** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Request Body**:
```json
{
  "olderThanDays": 90,
  "dryRun": true
}
```

**Parameters**:
- `olderThanDays` (integer, required): Delete documents older than N days
- `dryRun` (boolean, optional): Preview only, don't delete (default: true)

**Response**:
```json
{
  "dryRun": true,
  "documentsToDelete": 234,
  "estimatedStorageFreed": 1234567890,
  "estimatedStorageFreedGB": 1.15,
  "oldestDocument": "2025-08-15T10:30:00Z",
  "message": "Dry run: 234 documents would be deleted, freeing 1.15 GB"
}
```

**curl Example**:
```bash
# Preview cleanup
curl -X POST http://localhost:8080/api/admin/documents/cleanup \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ADMIN_TOKEN" \
  -d '{
    "olderThanDays": 90,
    "dryRun": true
  }'

# Execute cleanup
curl -X POST http://localhost:8080/api/admin/documents/cleanup \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ADMIN_TOKEN" \
  -d '{
    "olderThanDays": 90,
    "dryRun": false
  }'
```

---

### 25. GET /api/admin/documents/search

**Search documents** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Query Parameters**:
- `q` (string, required): Search query
- `field` (string, optional): Search field (filename, extractedText, description)
- `page` (integer, optional): Page number (default: 0)
- `size` (integer, optional): Page size (default: 20)

**Response**:
```json
{
  "results": [
    {
      "id": 123,
      "filename": "contract.pdf",
      "originalFilename": "Service Agreement 2026.pdf",
      "uploadedBy": "john.doe@example.com",
      "sessionId": 1,
      "uploadedAt": "2026-02-08T10:30:00Z",
      "relevanceScore": 0.95,
      "matchedText": "...force majeure clause..."
    }
  ],
  "page": 0,
  "size": 20,
  "total": 15,
  "totalPages": 1
}
```

**curl Example**:
```bash
curl -X GET "http://localhost:8080/api/admin/documents/search?q=force%20majeure&field=extractedText&page=0&size=20" \
  -H "Authorization: Bearer ADMIN_TOKEN"
```

---

### 26. POST /api/admin/documents/reprocess

**Reprocess document** with different extraction strategy (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Request Body**:
```json
{
  "documentId": 123,
  "strategy": "TESSERACT_OCR"
}
```

**Parameters**:
- `documentId` (integer, required): Document ID
- `strategy` (string, required): TIKA_NATIVE, TESSERACT_OCR, HYBRID

**Response**:
```json
{
  "documentId": 123,
  "oldStrategy": "TIKA_NATIVE",
  "newStrategy": "TESSERACT_OCR",
  "oldWordCount": 100,
  "newWordCount": 3450,
  "extractionTime": 45.2,
  "message": "Document reprocessed successfully"
}
```

**curl Example**:
```bash
curl -X POST http://localhost:8080/api/admin/documents/reprocess \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ADMIN_TOKEN" \
  -d '{
    "documentId": 123,
    "strategy": "TESSERACT_OCR"
  }'
```

---

## CacheAdminController

**All endpoints require ROLE_ADMIN**

### 27. POST /api/admin/cache/clear

**Clear cache** by namespace or all caches

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Request Body**:
```json
{
  "namespace": "llmCache",
  "clearAll": false
}
```

**Parameters**:
- `namespace` (string, optional): Cache namespace (llmCache, ragCache, queryCache, documentCache)
- `clearAll` (boolean, optional): Clear all caches (default: false)

**Response**:
```json
{
  "message": "Cache cleared successfully",
  "namespace": "llmCache",
  "keysCleared": 1234,
  "timestamp": "2026-02-08T10:30:00Z"
}
```

**curl Example**:
```bash
# Clear specific cache
curl -X POST http://localhost:8080/api/admin/cache/clear \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ADMIN_TOKEN" \
  -d '{"namespace": "llmCache"}'

# Clear all caches
curl -X POST http://localhost:8080/api/admin/cache/clear \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ADMIN_TOKEN" \
  -d '{"clearAll": true}'
```

---

### 28. GET /api/admin/cache/stats

**Get cache statistics** (admin only)

**Auth**: Authenticated  
**Role**: ROLE_ADMIN

**Response**:
```json
{
  "caches": [
    {
      "namespace": "llmCache",
      "keyCount": 1234,
      "hitRate": 0.72,
      "missRate": 0.28,
      "evictionCount": 45,
      "memoryUsageBytes": 52428800,
      "memoryUsageMB": 50.0,
      "ttl": 86400
    },
    {
      "namespace": "ragCache",
      "keyCount": 567,
      "hitRate": 0.85,
      "missRate": 0.15,
      "evictionCount": 12,
      "memoryUsageBytes": 20971520,
      "memoryUsageMB": 20.0,
      "ttl": 86400
    }
  ],
  "total": {
    "totalKeys": 1801,
    "totalMemoryBytes": 73400320,
    "totalMemoryMB": 70.0,
    "overallHitRate": 0.76
  }
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/api/admin/cache/stats \
  -H "Authorization: Bearer ADMIN_TOKEN"
```

---

## Actuator Endpoints

**Spring Boot Actuator endpoints for monitoring**

### 29. GET /actuator/health

**Check application health**

**Auth**: None (public)

**Response**:
```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "validationQuery": "isValid()"
      }
    },
    "redis": {
      "status": "UP",
      "details": {
        "version": "7.2.4"
      }
    },
    "diskSpace": {
      "status": "UP",
      "details": {
        "total": 500000000000,
        "free": 250000000000,
        "threshold": 10485760
      }
    }
  }
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/health
```

---

### 30. GET /actuator/health/liveness

**Kubernetes liveness probe**

**Auth**: None (public)

**Response**:
```json
{
  "status": "UP"
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/health/liveness
```

---

### 31. GET /actuator/health/readiness

**Kubernetes readiness probe**

**Auth**: None (public)

**Response**:
```json
{
  "status": "UP",
  "components": {
    "db": {"status": "UP"},
    "redis": {"status": "UP"}
  }
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/health/readiness
```

---

### 32. GET /actuator/info

**Get application info**

**Auth**: None (public)

**Response**:
```json
{
  "app": {
    "name": "Legal AI Assistant",
    "version": "1.0.0",
    "description": "Multi-agent legal AI system with RAG and contract analysis"
  },
  "java": {
    "version": "25",
    "vendor": "Oracle Corporation"
  },
  "spring": {
    "version": "3.5.9",
    "profile": "production"
  }
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/info
```

---

### 33. GET /actuator/prometheus

**Prometheus metrics endpoint**

**Auth**: None (public, but should be restricted in production)

**Response**: Prometheus exposition format
```
# HELP jvm_memory_used_bytes The amount of used memory
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Eden Space",} 1.048576E8
jvm_memory_used_bytes{area="nonheap",id="Metaspace",} 5.24288E7

# HELP llm_calls_total Total LLM API calls
# TYPE llm_calls_total counter
llm_calls_total{agent_type="GENERAL_LEGAL",model="gpt-4",cached="false",} 1234.0
llm_calls_total{agent_type="CONTRACT_ANALYSIS",model="gpt-4",cached="true",} 567.0

# HELP cache_gets_total Total cache get operations
# TYPE cache_gets_total counter
cache_gets_total{cache="llmCache",result="hit",} 8900.0
cache_gets_total{cache="llmCache",result="miss",} 3456.0
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/prometheus
```

See [Custom Metrics](../monitoring/custom-metrics.md) for all available metrics.

---

### 34. GET /actuator/metrics

**Get available metrics list**

**Auth**: None (public, but should be restricted in production)

**Response**:
```json
{
  "names": [
    "jvm.memory.used",
    "jvm.memory.max",
    "jvm.gc.pause",
    "http.server.requests",
    "llm.calls.total",
    "llm.call.duration",
    "cache.gets.total",
    "cache.size"
  ]
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/metrics
```

---

### 35. GET /actuator/metrics/{metricName}

**Get specific metric details**

**Auth**: None (public, but should be restricted in production)

**Path Parameters**:
- `metricName` (string, required): Metric name from /actuator/metrics

**Response**:
```json
{
  "name": "jvm.memory.used",
  "description": "The amount of used memory",
  "baseUnit": "bytes",
  "measurements": [
    {
      "statistic": "VALUE",
      "value": 524288000
    }
  ],
  "availableTags": [
    {
      "tag": "area",
      "values": ["heap", "nonheap"]
    },
    {
      "tag": "id",
      "values": ["G1 Eden Space", "G1 Old Gen", "Metaspace"]
    }
  ]
}
```

**curl Example**:
```bash
curl -X GET http://localhost:8080/actuator/metrics/jvm.memory.used

# With tag filters
curl -X GET "http://localhost:8080/actuator/metrics/jvm.memory.used?tag=area:heap"
```

---

## Rate Limiting

Rate limits apply per user per endpoint:

| Endpoint | Limit | Window |
|----------|-------|--------|
| POST /api/chat | 5 requests | 15 minutes |
| POST /api/documents/upload | 10 requests | 1 hour |
| POST /api/auth/login | 5 requests | 5 minutes |
| POST /api/auth/token | 5 requests | 5 minutes |
| All other /api/* | 100 requests | 1 hour |

**Rate limit headers**:
```
X-RateLimit-Limit: 5
X-RateLimit-Remaining: 3
X-RateLimit-Reset: 1707393300
```

**429 response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded. Try again in 15 minutes.",
  "path": "/api/chat",
  "retryAfter": 900
}
```

---

## Related Documentation

- [Authentication Guide](./authentication.md) — Session-based and JWT authentication
- [Configuration Reference](../configuration/reference.md) — API configuration
- [Security Model](../architecture/security-model.md) — Rate limiting and authorization
- [Monitoring](../monitoring/overview.md) — API metrics and logging
- [Troubleshooting](../troubleshooting.md) — Common API issues
