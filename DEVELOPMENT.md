# Local Development Setup Guide

This guide provides detailed instructions for setting up and running the Legal AI Assistant system locally for development.

## Table of Contents

1. [System Requirements](#system-requirements)
2. [Option A: Docker Compose (Recommended)](#option-a-docker-compose-recommended)
3. [Option B: Local Java Development](#option-b-local-java-development)
4. [Option C: Hybrid Setup](#option-c-hybrid-setup)
5. [Database Setup](#database-setup)
6. [Running Tests](#running-tests)
7. [Debugging](#debugging)
8. [Troubleshooting](#troubleshooting)
9. [Development Workflow](#development-workflow)

---

## System Requirements

### Minimum Requirements
- **Java**: 25 or later ([Download](https://www.oracle.com/java/technologies/downloads/))
- **Maven**: 3.9.x (included via `./mvnw` wrapper)
- **Git**: 2.30+

### For Docker-based Setup
- **Docker**: 20.10+ ([Install](https://docs.docker.com/get-docker/))
- **Docker Compose**: 2.0+ ([Install](https://docs.docker.com/compose/install/))

### For Native Local Development
- **PostgreSQL**: 16+ ([Install](https://www.postgresql.org/download/))
- **Redis**: 7+ ([Install](https://redis.io/docs/getting-started/installation/))
- **OpenAI API Key**: [Get one](https://platform.openai.com/api-keys)

### Hardware
- **Memory**: 4GB minimum (8GB recommended)
- **Disk**: 10GB free space
- **CPU**: 2+ cores

---

## Option A: Docker Compose (Recommended)

Docker Compose runs the entire stack with PostgreSQL, Redis, and the application in containers.

### Step 1: Clone the Repository

```bash
git clone <repository-url>
cd legal-ai-assistant
```

### Step 2: Create Environment File

Create a `.env` file in the root directory with required variables:

```bash
cat > .env << 'EOF'
# JWT Configuration
JWT_SECRET=your-256-bit-secret-key-minimum-32-characters

# OpenAI API Key
OPENAI_API_KEY=sk-your-openai-api-key-here

# PostgreSQL Configuration
POSTGRES_USER=legal_ai
POSTGRES_PASSWORD=secure-password-for-local-dev
POSTGRES_DB=legal_ai_db

# Redis Configuration (optional - defaults shown below)
REDIS_HOST=redis
REDIS_PORT=6379
REDIS_PASSWORD=
REDIS_DATABASE=0

# Spring Boot Configuration
SPRING_PROFILE=docker
EOF
```

**Important:**
- Replace `your-openai-api-key-here` with your actual OpenAI API key
- Use a strong JWT_SECRET (min 32 characters, ideally 256-bit)
- For local development, simple passwords are acceptable

### Step 3: Start Services

```bash
# Start all services (PostgreSQL, Redis, Application)
docker-compose up -d

# Verify services are running
docker-compose ps
```

**Expected output:**
```
NAME                     STATUS
legal-ai-postgres        Up (healthy)
legal-ai-redis           Up (healthy)
legal-ai-app             Up (healthy)
```

### Step 4: Wait for Application Startup

```bash
# Check logs until application is ready
docker-compose logs -f app

# Look for this message:
# "Started LegalAiAssistantApplication in X.XXX seconds"
```

### Step 5: Access the Application

Open your browser and navigate to:
```
http://localhost:8080
```

### Common Docker Commands

```bash
# View real-time logs
docker-compose logs -f app

# Stop all services
docker-compose down

# Stop and remove volumes (clears database)
docker-compose down -v

# Restart a service
docker-compose restart app

# Run a command inside container
docker-compose exec app /bin/bash

# Check PostgreSQL
docker-compose exec postgres psql -U legal_ai -d legal_ai_db -c "\dt"

# Check Redis
docker-compose exec redis redis-cli PING
docker-compose exec redis redis-cli KEYS "*"
```

---

## Option B: Local Java Development

Run the application natively on your machine with services via Docker.

### Step 1: Start Infrastructure Services

Start only PostgreSQL and Redis in Docker:

```bash
docker-compose up -d postgres redis
```

### Step 2: Create Environment Variables

```bash
# Export to current shell
export JWT_SECRET="your-256-bit-secret-key-minimum-32-characters"
export OPENAI_API_KEY="sk-your-openai-api-key-here"
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/legal_ai_db"
export SPRING_DATASOURCE_USERNAME="legal_ai"
export SPRING_DATASOURCE_PASSWORD="secure-password-for-local-dev"
export REDIS_HOST="localhost"
export REDIS_PORT="6379"

# Or save to ~/.bashrc or ~/.zshrc for persistence
cat >> ~/.bashrc << 'EOF'
export JWT_SECRET="your-256-bit-secret-key-minimum-32-characters"
export OPENAI_API_KEY="sk-your-openai-api-key-here"
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/legal_ai_db"
export SPRING_DATASOURCE_USERNAME="legal_ai"
export SPRING_DATASOURCE_PASSWORD="secure-password-for-local-dev"
export REDIS_HOST="localhost"
export REDIS_PORT="6379"
EOF
```

### Step 3: Wait for Services

```bash
# Check PostgreSQL is ready
docker-compose exec postgres pg_isready -U legal_ai

# Check Redis is ready
docker-compose exec redis redis-cli PING
```

### Step 4: Build the Project

```bash
./mvnw clean package -DskipTests
```

### Step 5: Run the Application

```bash
# Option 1: Maven Spring Boot plugin
./mvnw spring-boot:run

# Option 2: Run compiled JAR
java -jar target/legal-ai-assistant-*.jar

# Option 3: IDE - Run LegalAiAssistantApplication.java directly
# (In IntelliJ, VS Code, etc.)
```

### Step 6: Access the Application

```
http://localhost:8080
```

### Useful Commands

```bash
# Build without tests
./mvnw clean package -DskipTests

# Build with tests
./mvnw clean package

# Run only unit tests (exclude integration tests)
./mvnw test -Dtest="com.advansys.legal_ai_assistant.service.**,com.advansys.legal_ai_assistant.analysis.**,com.advansys.legal_ai_assistant.controller.**"

# Run with debug logging
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-Dlogging.level.com.advansys=DEBUG"

# Check Maven dependencies
./mvnw dependency:tree
```

---

## Option C: Hybrid Setup

Run PostgreSQL and Redis natively with Java development.

### Prerequisites

```bash
# On macOS
brew install postgresql redis

# On Ubuntu/Debian
sudo apt-get install postgresql redis-server

# On Windows
# Download PostgreSQL from postgresql.org
# Download Redis from github.com/microsoftarchive/redis/releases
```

### Step 1: Start Services

**PostgreSQL:**
```bash
# macOS/Linux
pg_ctl -D /usr/local/var/postgres start

# Or via Homebrew
brew services start postgresql

# Create database and user
createuser -P legal_ai  # password: secure-password-for-local-dev
createdb -O legal_ai legal_ai_db

# Verify
psql -U legal_ai -d legal_ai_db -c "SELECT version();"
```

**Redis:**
```bash
# macOS/Linux
redis-server

# Or via Homebrew
brew services start redis
```

### Step 2: Set Environment Variables

```bash
export JWT_SECRET="your-256-bit-secret-key-minimum-32-characters"
export OPENAI_API_KEY="sk-your-openai-api-key-here"
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/legal_ai_db"
export SPRING_DATASOURCE_USERNAME="legal_ai"
export SPRING_DATASOURCE_PASSWORD="secure-password-for-local-dev"
export REDIS_HOST="localhost"
export REDIS_PORT="6379"
```

### Step 3: Run Application

```bash
./mvnw spring-boot:run
```

---

## Database Setup

### Initial Database Creation

The application uses Hibernate with `spring.jpa.hibernate.ddl-auto=update`, which automatically creates tables on startup.

**Manual verification:**
```bash
# Connect to PostgreSQL
psql -U legal_ai -d legal_ai_db

# List tables
\dt

# Expected tables include:
# - users
# - chat_history
# - session_documents
# - analysis_jobs
# - comparison_jobs
```

### Database Configuration

Key settings in `application.properties`:

```properties
# Automatic schema creation/update
spring.jpa.hibernate.ddl-auto=update

# PostgreSQL dialect
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQL16Dialect

# Vector extension for pgvector
spring.ai.vectorstore.pgvector.enabled=true
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536
```

### Reset Database

```bash
# Option 1: Via Docker Compose (removes all data)
docker-compose down -v
docker-compose up -d

# Option 2: Via psql (removes tables but keeps database)
psql -U legal_ai -d legal_ai_db -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"

# Option 3: Manual cleanup
docker-compose exec postgres psql -U legal_ai -d legal_ai_db -c "TRUNCATE TABLE chat_history, session_documents, users CASCADE;"
```

---

## Running Tests

### Unit Tests Only (No Docker Required)

```bash
# Run all unit tests
./mvnw test

# Run specific test class
./mvnw test -Dtest=ChatControllerTest

# Run tests matching pattern
./mvnw test -Dtest="*Service*"

# Run with coverage report
./mvnw jacoco:report
```

**Expected:** 100 tests passing

### Integration Tests (Requires Docker)

```bash
# Ensure PostgreSQL and Redis are running
docker-compose up -d postgres redis

# Run integration tests
./mvnw test

# Run specific integration test
./mvnw test -Dtest=CacheIntegrationTest
```

### Test Organization

```
src/test/java/com/advansys/legal_ai_assistant/
├── service/              # Service unit tests (no containers)
├── controller/           # Controller unit tests (MockMvc)
├── analysis/            # Analysis engine unit tests
├── security/            # Security/JWT unit tests
├── cache/               # Cache service unit tests
└── integration/         # Integration tests (require Testcontainers)
    ├── CacheIntegrationTest
    ├── AuthIntegrationTest
    ├── SessionPersistenceTest
    └── ContractAnalysisIntegrationTest
```

### View Test Results

```bash
# After running tests, view HTML report
open target/surefire-reports/index.html

# Or check Maven output for summary
./mvnw test 2>&1 | grep "Tests run:"
```

---

## Debugging

### Enable Debug Mode

```bash
# Option 1: Via Maven
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005"

# Option 2: Direct Java
java -agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005 -jar target/*.jar

# Option 3: In Docker
docker-compose exec app java -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005 -jar app.jar
```

### IDE Setup

**IntelliJ IDEA:**
1. Run > Edit Configurations
2. Click "+" and select "Remote"
3. Set Host: localhost, Port: 5005
4. Click "Debug"

**VS Code:**
Add to `.vscode/launch.json`:
```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "name": "Attach",
      "type": "java",
      "request": "attach",
      "hostName": "localhost",
      "port": 5005
    }
  ]
}
```

### View Logs

**Docker Compose:**
```bash
# Follow application logs
docker-compose logs -f app

# View logs from specific service
docker-compose logs postgres
docker-compose logs redis
```

**Local Development:**
```bash
# Enable debug logging
export LOGGING_LEVEL_ROOT=INFO
export LOGGING_LEVEL_COM_ADVANSYS=DEBUG
./mvnw spring-boot:run
```

### Log Configuration

Edit `src/main/resources/application.properties`:

```properties
# Log levels
logging.level.root=INFO
logging.level.com.advansys=DEBUG
logging.level.org.springframework.web=DEBUG
logging.level.org.springframework.security=DEBUG

# Log format
logging.pattern.console=%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n
```

---

## Troubleshooting

### Docker Compose Issues

**Problem:** `docker-compose: command not found`
```bash
# Solution: Install Docker Compose
brew install docker-compose  # macOS
sudo apt-get install docker-compose  # Ubuntu
```

**Problem:** `Cannot connect to Docker daemon`
```bash
# Solution: Start Docker
open -a Docker  # macOS
sudo systemctl start docker  # Ubuntu
```

**Problem:** Port 8080 already in use
```bash
# Solution: Kill process using port
lsof -i :8080  # Find process
kill -9 <PID>  # Kill it

# Or use different port
docker-compose run -p 8081:8080 app
```

### PostgreSQL Connection Issues

**Problem:** `FATAL: password authentication failed`
```bash
# Solution: Check credentials in .env file
# Default: user=legal_ai, password=secure-password-for-local-dev

# Reset PostgreSQL password
docker-compose exec postgres psql -U postgres -c "ALTER USER legal_ai WITH PASSWORD 'new-password';"
```

**Problem:** `Relation "users" does not exist`
```bash
# Solution: Database schema not created yet
# This happens on first startup - wait for app to initialize
docker-compose logs app | grep "schema"

# Or manually initialize
docker-compose exec postgres psql -U legal_ai -d legal_ai_db << 'EOF'
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY,
  username VARCHAR(255) UNIQUE NOT NULL,
  email VARCHAR(255) UNIQUE,
  password VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
EOF
```

### Redis Connection Issues

**Problem:** `NOAUTH Authentication required`
```bash
# Solution: Redis password mismatch
# Check .env REDIS_PASSWORD matches docker-compose.yml

# Or disable password for dev
# Edit docker-compose.yml redis service:
# command: redis-server --requirepass ""
```

**Problem:** Redis connection timeout
```bash
# Solution: Redis service not running
docker-compose ps redis
docker-compose restart redis

# Check Redis is accessible
docker-compose exec redis redis-cli PING
# Should return: PONG
```

### Java/Maven Issues

**Problem:** `JAVA_HOME not set`
```bash
# Solution: Set JAVA_HOME
export JAVA_HOME=$(/usr/libexec/java_home)  # macOS

# Or verify Java version
java -version
```

**Problem:** `Maven dependencies not downloaded`
```bash
# Solution: Clear cache and rebuild
./mvnw clean install -U

# Or check settings.xml
cat ~/.m2/settings.xml
```

**Problem:** `Port 5005 already in use (debug)`
```bash
# Solution: Change debug port
./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5006"
```

### API Authentication Issues

**Problem:** `401 Unauthorized` on API calls
```bash
# Solution 1: Create user account first
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"TestPass123","email":"test@example.com"}'

# Solution 2: Obtain valid JWT token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"TestPass123"}' \
  | jq -r '.accessToken')

# Use token in requests
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/chat/route
```

**Problem:** `Invalid JWT token`
```bash
# Solution: Ensure JWT_SECRET is set consistently
echo $JWT_SECRET  # Verify it's set
# Length should be >= 32 characters
```

---

## Development Workflow

### Creating a Feature Branch

```bash
# Create branch from main
git checkout -b feature/my-feature

# Make changes and test
./mvnw test

# Commit with descriptive message
git add -A
git commit -m "feat: add my-feature

- Detailed description
- What was changed
- Why it was changed"

# Push to origin
git push -u origin feature/my-feature
```

### Making API Requests

**Example: Chat API**
```bash
# Step 1: Get JWT token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"TestPass123"}' \
  | jq -r '.accessToken')

# Step 2: Stream chat response
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Accept: text/event-stream" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "message": "What are the key elements of a valid contract?",
    "sessionId": "my-session-123"
  }'
```

**Example: Contract Analysis**
```bash
# Assuming token from above

# Upload document (assuming file exists)
# Then analyze
curl -X POST http://localhost:8080/api/contracts/{documentId}/analyze \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"analysisType":"FULL"}'

# Check status
curl -X GET "http://localhost:8080/api/contracts/analysis/{jobId}/status" \
  -H "Authorization: Bearer $TOKEN"
```

### Cache Management

```bash
# View cache statistics
curl -X GET http://localhost:8080/api/admin/cache/stats

# Invalidate specific cache namespace
curl -X POST http://localhost:8080/api/admin/cache/invalidate/chat

# View Redis data
docker-compose exec redis redis-cli KEYS "*"
docker-compose exec redis redis-cli GET "legal-ai:chat:user-id"
```

### Common Development Tasks

**Restart without losing data:**
```bash
docker-compose restart app
```

**Completely reset (clears all data):**
```bash
docker-compose down -v
docker-compose up -d
```

**View application configuration:**
```bash
docker-compose exec app env | grep SPRING
docker-compose exec app env | grep OPENAI
```

**Access application database directly:**
```bash
docker-compose exec postgres psql -U legal_ai -d legal_ai_db

# Then SQL commands:
\dt                    # List tables
SELECT * FROM users;   # Query data
\q                     # Quit
```

---

## Performance Optimization

### For Development Speed

```bash
# Skip tests during build
./mvnw package -DskipTests

# Use FastIncrementalBuild in IDE
# Settings > Build, Execution, Deployment > Compiler > Allow parallel run

# Cache Maven dependencies
./mvnw dependency:go-offline
```

### Database Query Optimization

```bash
# Enable SQL logging
export LOGGING_LEVEL_ORG_HIBERNATE_SQL=DEBUG
export LOGGING_LEVEL_ORG_HIBERNATE_TYPE_DESCRIPTOR_SQL_BASICBINDER=TRACE
./mvnw spring-boot:run
```

### Redis Cache Monitoring

```bash
# Monitor all Redis commands in real-time
docker-compose exec redis redis-cli MONITOR

# Check cache hit ratio
docker-compose exec redis redis-cli INFO stats | grep hits
```

---

## Useful Resources

- **Spring Boot Documentation**: https://spring.io/projects/spring-boot
- **Spring AI**: https://spring.io/projects/spring-ai
- **PostgreSQL**: https://www.postgresql.org/docs/
- **Redis**: https://redis.io/docs/
- **Docker**: https://docs.docker.com/

---

## Getting Help

1. **Check logs** - Most issues are visible in logs:
   ```bash
   docker-compose logs app | grep ERROR
   ```

2. **Verify services** - Ensure all services are running:
   ```bash
   docker-compose ps
   ```

3. **Reset and retry** - Sometimes a clean restart helps:
   ```bash
   docker-compose down -v
   docker-compose up -d
   ```

4. **Check environment variables** - Ensure all required vars are set:
   ```bash
   env | grep -E "JWT_SECRET|OPENAI_API_KEY|REDIS"
   ```

---

## Next Steps

After successfully running the application locally:

1. **Create a test user** - Register and login
2. **Try chat API** - Send a test message
3. **Upload a document** - Test contract analysis
4. **Check cache stats** - Verify caching is working
5. **Run tests** - Ensure everything passes
6. **Read architecture docs** - Understand the system design

For production deployment, see [DEPLOYMENT.md](DEPLOYMENT.md).
