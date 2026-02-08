# Deployment Guide

This guide covers deployment options for the Legal AI Assistant application.

## Prerequisites

- Docker and Docker Compose installed
- Git
- Access to a PostgreSQL database with pgvector extension (for production)

## Quick Start (Local Development)

```bash
# Clone the repository
git clone <repository-url>
cd legal-ai-assistant

# Start with Docker Compose
docker-compose up -d
```

The application will be available at `http://localhost:8080`.

## Building the Docker Image

```bash
# Build with default tag (latest)
./build-docker.sh

# Build with custom tag
./build-docker.sh v1.0.0
```

## Environment Variables

**Quick reference** — See [Configuration Reference](./docs/configuration/reference.md) for complete list of 80+ properties.

| Variable | Description | Default | Required |
|----------|-------------|---------|----------|
| `JWT_SECRET` | Secret key for JWT signing (min 32 chars) | dev-secret-* | Yes (production) |
| `JWT_EXPIRATION_MS` | JWT token expiration in milliseconds | 3600000 | No |
| `SPRING_DATASOURCE_URL` | PostgreSQL connection URL | jdbc:postgresql://... | Yes |
| `SPRING_DATASOURCE_USERNAME` | Database username | postgres | Yes |
| `SPRING_DATASOURCE_PASSWORD` | Database password | postgres | Yes |
| `REDIS_HOST` | Redis hostname | localhost | Yes |
| `REDIS_PORT` | Redis port | 6379 | No |
| `REDIS_PASSWORD` | Redis password (optional) | (empty) | No |
| `REDIS_DATABASE` | Redis database index | 0 | No |
| `REDIS_SSL_ENABLED` | Enable Redis TLS/SSL | false | No |
| `SESSION_NAMESPACE` | Spring Session namespace | legal-ai:docker:session | No |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | docker | No |

## Deployment Options

### Option 1: Docker Compose (Development/Small Scale)

Suitable for development and small deployments.

```bash
# Create .env file with production values
cat > .env << EOF
JWT_SECRET=your-secure-secret-at-least-32-characters-long
POSTGRES_DB=legal_ai
POSTGRES_USER=postgres
POSTGRES_PASSWORD=secure-password
REDIS_HOST=redis
REDIS_PORT=6379
EOF

# Start services
docker-compose up -d

# View logs
docker-compose logs -f app

# Stop services
docker-compose down
```

#### Monitoring Stack (Docker Compose)

The monitoring stack is included in docker-compose:

- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin / ${GRAFANA_ADMIN_PASSWORD:-admin})
- Loki: http://localhost:3100 (internal)

Dashboards are auto-provisioned under Operations and Data Science folders.

**See [Monitoring Overview](./docs/monitoring/overview.md)** for complete monitoring setup, dashboard descriptions, and query examples.

### Option 2: Single VM Deployment

For simple production deployments on a single server.

#### 1. Server Setup

```bash
# Install Docker
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER

# Install Docker Compose
sudo apt install docker-compose-plugin
```

#### 2. Deploy Application

```bash
# Clone repository
git clone <repository-url>
cd legal-ai-assistant

# Create production environment file
cp .env.example .env
# Edit .env with production values

# Build and start
./build-docker.sh
docker-compose up -d
```

#### 3. Configure Reverse Proxy (Nginx)

```nginx
server {
    listen 80;
    server_name your-domain.com;

    location / {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

#### 4. Enable HTTPS with Certbot

```bash
sudo apt install certbot python3-certbot-nginx
sudo certbot --nginx -d your-domain.com
```

### Option 3: AWS Deployment

#### Using ECS with Fargate

1. **Push image to ECR**
```bash
# Authenticate
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <account-id>.dkr.ecr.us-east-1.amazonaws.com

# Tag and push
docker tag legal-ai-app:latest <account-id>.dkr.ecr.us-east-1.amazonaws.com/legal-ai-app:latest
docker push <account-id>.dkr.ecr.us-east-1.amazonaws.com/legal-ai-app:latest
```

2. **Create RDS PostgreSQL**
   - Engine: PostgreSQL 16
   - Enable pgvector extension after creation
   - Store credentials in AWS Secrets Manager

3. **Create ECS Service**
   - Create task definition with container image
   - Configure environment variables from Secrets Manager
   - Create service with desired count
   - Attach Application Load Balancer

### Option 4: Kubernetes Deployment

#### Monitoring Stack (Kubernetes)

The base kustomization includes Prometheus, Grafana, Loki, and Promtail. Deploy with:

```bash
kubectl apply -k k8s/overlays/local
```

Local Grafana is exposed via NodePort (30030). Production overlays set Grafana to LoadBalancer.

#### Kubernetes Manifests

**deployment.yaml**
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: legal-ai-app
spec:
  replicas: 2
  selector:
    matchLabels:
      app: legal-ai-app
  template:
    metadata:
      labels:
        app: legal-ai-app
    spec:
      containers:
      - name: app
        image: legal-ai-app:latest
        ports:
        - containerPort: 8080
        env:
        - name: JWT_SECRET
          valueFrom:
            secretKeyRef:
              name: legal-ai-secrets
              key: jwt-secret
        - name: SPRING_DATASOURCE_URL
          valueFrom:
            configMapKeyRef:
              name: legal-ai-config
              key: database-url
        - name: REDIS_HOST
          valueFrom:
            configMapKeyRef:
              name: app-config
              key: REDIS_HOST
        - name: REDIS_PORT
          valueFrom:
            configMapKeyRef:
              name: app-config
              key: REDIS_PORT
        - name: REDIS_SSL_ENABLED
          valueFrom:
            configMapKeyRef:
              name: app-config
              key: REDIS_SSL_ENABLED
        - name: SPRING_PROFILES_ACTIVE
          value: "docker"
        livenessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5
        resources:
          requests:
            memory: "512Mi"
            cpu: "250m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
```

**service.yaml**
```yaml
apiVersion: v1
kind: Service
metadata:
  name: legal-ai-service
spec:
  selector:
    app: legal-ai-app
  ports:
  - port: 80
    targetPort: 8080
  type: LoadBalancer
```

**secrets.yaml**
```yaml
apiVersion: v1
kind: Secret
metadata:
  name: legal-ai-secrets
type: Opaque
stringData:
  jwt-secret: "your-secure-secret-at-least-32-characters-long"
  db-password: "your-database-password"
```

#### Deploy to Kubernetes

```bash
kubectl apply -f secrets.yaml
kubectl apply -f deployment.yaml
kubectl apply -f service.yaml
```

## Health Checks

The application exposes health endpoints via Spring Actuator:

| Endpoint | Description |
|----------|-------------|
| `/actuator/health` | Application health status |
| `/actuator/info` | Application info |

## Production Checklist

- [ ] Set strong `JWT_SECRET` (minimum 32 characters)
- [ ] Use managed PostgreSQL with automated backups
- [ ] Enable HTTPS/TLS
- [ ] Configure firewall rules
- [ ] Set up monitoring and alerting
- [ ] Configure log aggregation
- [ ] Set up CI/CD pipeline
- [ ] Test disaster recovery procedures
- [ ] Review security configurations

## Troubleshooting

### Application won't start

```bash
# Check logs
docker-compose logs app

# Check if port is in use
lsof -i :8080
```

### Database connection issues

```bash
# Test database connectivity
docker-compose exec postgres psql -U postgres -d legal_ai -c "SELECT 1"

# Check database logs
docker-compose logs postgres
```

### Memory issues

Increase JVM heap size by adding to `docker-compose.yml`:

```yaml
environment:
  JAVA_OPTS: "-Xmx1g -Xms512m"
```