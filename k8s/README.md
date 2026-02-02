# Kubernetes Manifests

This directory contains Kustomize-based Kubernetes manifests for deploying Legal AI Assistant across local, staging, and production environments.

## Prerequisites

### Local Cluster Setup (choose one)

**Option 1: Docker Desktop Kubernetes (Recommended for developers)**
```bash
# Enable in Docker Desktop Settings → Kubernetes → Enable Kubernetes
# Verify:
kubectl cluster-info
```

**Option 2: minikube**
```bash
# Install minikube
curl -LO https://storage.googleapis.com/minikube/releases/latest/minikube-linux-amd64
sudo install minikube-linux-amd64 /usr/local/bin/minikube

# Start cluster with sufficient resources
minikube start --memory=4096 --cpus=2

# Verify:
minikube status
```

**Option 3: kind (Kubernetes IN Docker)**
```bash
# Install kind
curl -Lo ./kind https://kind.sigs.k8s.io/dl/v0.20.0/kind-linux-amd64
chmod +x ./kind
sudo mv ./kind /usr/local/bin/kind

# Create cluster
kind create cluster --name legal-ai

# Verify:
kind get clusters
```

### Required Environment Variables

Before deployment, set these environment variables:
```bash
export JWT_SECRET="your-256-bit-secret-key"
export OPENAI_API_KEY="sk-..."
export POSTGRES_PASSWORD="your-secure-password"  # Required for local
export SPRING_DATASOURCE_PASSWORD="$POSTGRES_PASSWORD"

# Optional AI providers:
export ANTHROPIC_API_KEY="sk-ant-..."
export GOOGLE_AI_GEMINI_API_KEY="AI..."
```

## Structure

```
k8s/
├── base/                # Shared manifests (13 files)
├── overlays/
│   ├── local/           # Local dev (minikube/kind)
│   ├── staging/         # Staging environment
│   └── production/      # Production environment
├── scripts/             # Deployment helpers
└── ARCHITECTURE.md      # Resource relationship diagram
```

## Quick Start (Local Development)

```bash
# 1. Build Docker image
./build-docker.sh

# 2. Load image into local cluster (if using kind)
kind load docker-image legal-ai-app:latest --name legal-ai

# 3. Create secrets
export JWT_SECRET="dev-secret-change-in-prod"
export OPENAI_API_KEY="sk-..."
export POSTGRES_PASSWORD="postgres"
export SPRING_DATASOURCE_PASSWORD="postgres"
./k8s/scripts/create-secrets.sh local

# 4. Deploy to local cluster
./k8s/scripts/deploy-local.sh

# 5. Verify deployment
./k8s/scripts/health-check.sh
```

## All Commands

```bash
# Create secrets for an environment
./k8s/scripts/create-secrets.sh local|staging|production

# Deploy to environment
./k8s/scripts/deploy-local.sh
./k8s/scripts/deploy-staging.sh
./k8s/scripts/deploy-production.sh

# Health check
./k8s/scripts/health-check.sh

# Update config and restart
./k8s/scripts/update-config.sh local

# Production rollback
./k8s/scripts/deploy-production.sh --rollback

# Cleanup all resources
./k8s/scripts/cleanup.sh
```

## Manual Deployment

```bash
# Validate manifests (dry-run)
kubectl kustomize k8s/overlays/local

# Apply to cluster
kubectl apply -k k8s/overlays/local

# Watch deployment progress
kubectl rollout status deployment/legal-ai-assistant -n legal-ai

# Access application
# Local: http://localhost:30080/actuator/health
# Staging/Prod: via Ingress domain
```

## Troubleshooting

```bash
# Check pod status
kubectl get pods -n legal-ai

# View pod logs
kubectl logs -f deployment/legal-ai-assistant -n legal-ai

# Describe pod for events
kubectl describe pod -l app=legal-ai-assistant -n legal-ai

# Check service endpoints
kubectl get endpoints -n legal-ai

# Test database connectivity
kubectl exec -it deployment/legal-ai-assistant -n legal-ai -- \
  curl http://localhost:8080/actuator/health/readiness
```

## Environment Comparison

| Feature | Local | Staging | Production |
|---------|-------|---------|------------|
| Service Type | NodePort (30080) | LoadBalancer | LoadBalancer |
| Database | StatefulSet | Managed DB | Managed DB |
| Replicas | 1 | 2-10 (HPA) | 2-10 (HPA) |
| Memory | 1Gi | 1.5Gi | 2Gi |
| CPU | 500m-2000m | 750m-3000m | 1000m-4000m |
| Ingress | Optional | Yes | Yes + TLS |

## Notes

- Secrets are generated per environment and are ignored by git
- Never commit actual secret values to the repository
- Production uses managed database (RDS/Cloud SQL/Azure DB)
- Use `kubectl apply --dry-run=client` to validate before applying
- See [ARCHITECTURE.md](./ARCHITECTURE.md) for resource relationships
