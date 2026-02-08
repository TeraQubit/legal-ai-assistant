# Quick Start - 5 Minutes to Running

**Need more details?** See the [complete setup guide](./docs/getting-started/local-setup.md) or [troubleshooting guide](./docs/troubleshooting.md) for common issues.

## For Impatient Developers

### 1. Prerequisites (1 min)

```bash
# Check Java version
java -version  # Should be 25+

# Check Docker
docker --version && docker-compose --version
```

### 2. Get API Key (2 min)

1. Go to https://platform.openai.com/api-keys
2. Create new API key
3. Copy it (you'll need it in step 3)

### 3. Start Everything (2 min)

```bash
# Clone repo
git clone <repo-url>
cd legal-ai-assistant

# Create .env file
cat > .env << 'EOF'
JWT_SECRET=dev-secret-key-must-be-at-least-32-characters-long-ok
OPENAI_API_KEY=sk-YOUR-KEY-HERE
POSTGRES_PASSWORD=password
EOF

# Start services
docker-compose up -d

# Wait ~30 seconds for startup, then open browser
open http://localhost:8080
```

**That's it!** The app is running.

### Monitoring (Optional)

Open the monitoring stack:

- Grafana: http://localhost:3000 (admin / ${GRAFANA_ADMIN_PASSWORD:-admin})
- Prometheus: http://localhost:9090
- Loki: http://localhost:3100 (internal)

---

## Common Commands

### View Status
```bash
docker-compose ps
docker-compose logs -f app
```

### Stop Everything
```bash
docker-compose down
```

### Reset Everything
```bash
docker-compose down -v
docker-compose up -d
```

### Run Tests
```bash
./mvnw test
```

### Access Database
```bash
docker-compose exec postgres psql -U legal_ai -d legal_ai_db
```

### Access Redis
```bash
docker-compose exec redis redis-cli
```

---

## Need Help?

- **Setup Issues**: [Troubleshooting Guide](./docs/troubleshooting.md#setup-issues) — Port conflicts, connection failures, API keys
- **Detailed Setup**: [Local Setup Guide](./docs/getting-started/local-setup.md) — Step-by-step instructions with verification
- **Prerequisites**: [Prerequisites Guide](./docs/getting-started/prerequisites.md) — Tool requirements and installation

---

## API Quick Test

```bash
# 1. Create user
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"Test123!","email":"test@test.com"}'

# 2. Get token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"Test123!"}' \
  | jq -r '.accessToken')

# 3. Ask a question
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message":"What is a contract?","sessionId":"test"}'
```

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Port 8080 in use | `lsof -i :8080` then `kill -9 <PID>` |
| Docker not running | `open -a Docker` (macOS) or `sudo systemctl start docker` (Linux) |
| Can't connect to DB | Wait 30 sec for startup, check `docker-compose logs postgres` |
| Auth fails | Create user first with `/api/auth/register` |
| Tests fail | Ensure `docker-compose up -d postgres redis` before running tests |

---

## Next Steps

- Read [DEVELOPMENT.md](DEVELOPMENT.md) for detailed setup
- Check [README.md](README.md) for API documentation
- See [DEPLOYMENT.md](DEPLOYMENT.md) for production setup
