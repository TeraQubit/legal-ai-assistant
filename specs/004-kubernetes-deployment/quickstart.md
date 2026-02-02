# Quickstart: Kubernetes Deployment

**Feature**: 004-kubernetes-deployment
**Date**: 2026-02-02
**Purpose**: Step-by-step deployment guides for local development and cloud production

## Prerequisites

- **kubectl** 1.25+ installed and configured
- **Docker** for building images
- **Kubernetes cluster**:
  - Local: Docker Desktop Kubernetes, minikube, or kind
  - Cloud: AKS, EKS, or GKE cluster provisioned
- **Git** for cloning repository

## Table of Contents

1. [Local Development Deployment](#local-development-deployment)
2. [Staging Deployment](#staging-deployment)
3. [Production Deployment](#production-deployment)
4. [Verification and Testing](#verification-and-testing)
5. [Common Operations](#common-operations)
6. [Troubleshooting](#troubleshooting)

---

## Local Development Deployment

### Step 1: Enable Kubernetes in Docker Desktop

```bash
# macOS/Windows: Enable in Docker Desktop Settings → Kubernetes → Enable Kubernetes
# Linux: Use minikube or kind

# Verify cluster is running
kubectl cluster-info
kubectl get nodes
```

### Step 2: Build Docker Image

```bash
# Navigate to project root
cd /path/to/legal-ai-assistant

# Build application image
./build-docker.sh

# Verify image exists
docker images | grep legal-ai-assistant
```

### Step 3: Create Secrets

```bash
# Create secrets from environment variables (NEVER commit secrets)
cd k8s
./scripts/create-secrets.sh local

# This creates k8s/overlays/local/app-secrets.yaml from environment variables:
# - JWT_SECRET
# - OPENAI_API_KEY
# - ANTHROPIC_API_KEY (optional)
# - GOOGLE_AI_GEMINI_API_KEY (optional)
```

**Example create-secrets.sh usage**:
```bash
export JWT_SECRET="dev-secret-key-min-32-characters-long"
export OPENAI_API_KEY="sk-..."
./scripts/create-secrets.sh local
```

### Step 4: Deploy to Local Cluster

```bash
# Deploy using Kustomize
kubectl apply -k k8s/overlays/local

# Watch pod startup
kubectl get pods -w -n legal-ai-dev
```

**Expected output**:
```
NAME                                   READY   STATUS    RESTARTS   AGE
legal-ai-assistant-7d9f8b5c4d-abc12    0/1     Running   0          15s
postgres-0                             1/1     Running   0          30s
```

### Step 5: Access Application

```bash
# Get NodePort
kubectl get svc -n legal-ai-dev legal-ai-assistant

# Access application (NodePort example: 30080)
curl http://localhost:30080/actuator/health

# Or port-forward for standard port
kubectl port-forward -n legal-ai-dev svc/legal-ai-assistant 8080:80
curl http://localhost:8080/actuator/health
```

### Step 6: Verify Database Connection

```bash
# Check application logs
kubectl logs -n legal-ai-dev -l app=legal-ai-assistant --tail=50

# Expected: "HikariPool-1 - Start completed" and "Started LegalAiAssistantApplication"

# Check database
kubectl exec -n legal-ai-dev postgres-0 -- psql -U postgres -d legal_ai -c "SELECT version();"
```

**Success Criteria**:
- ✅ All pods in `Running` state within 2 minutes
- ✅ `/actuator/health` returns `{"status":"UP"}`
- ✅ Database connection established (check logs)
- ✅ Application accessible via NodePort or port-forward

---

## Staging Deployment

### Prerequisites
- Kubernetes cluster provisioned (AKS/EKS/GKE)
- kubectl configured to access staging cluster
- Container registry access (Docker Hub, ghcr.io, or cloud provider registry)
- Managed PostgreSQL database created

### Step 1: Configure kubectl for Staging Cluster

**AWS EKS**:
```bash
aws eks update-kubeconfig --name legal-ai-staging --region us-east-1
kubectl config current-context  # Verify correct cluster
```

**Azure AKS**:
```bash
az aks get-credentials --resource-group legal-ai-rg --name legal-ai-staging
kubectl config current-context
```

**Google GKE**:
```bash
gcloud container clusters get-credentials legal-ai-staging --region us-central1
kubectl config current-context
```

### Step 2: Create Namespace

```bash
kubectl create namespace legal-ai-staging
kubectl config set-context --current --namespace=legal-ai-staging
```

### Step 3: Push Docker Image to Registry

```bash
# Tag image for registry
docker tag legal-ai-assistant:latest ghcr.io/your-org/legal-ai-assistant:v1.0.0

# Login to registry
echo $GITHUB_TOKEN | docker login ghcr.io -u your-username --password-stdin

# Push image
docker push ghcr.io/your-org/legal-ai-assistant:v1.0.0
```

### Step 4: Create Secrets with Staging Credentials

```bash
# Set staging environment variables
export JWT_SECRET="staging-secret-256-bit-min-32-chars"
export DB_HOST="legal-ai-staging.postgres.database.azure.com"
export DB_PASSWORD="secure-staging-password"
export OPENAI_API_KEY="sk-..."

# Create secrets
kubectl create secret generic app-secrets -n legal-ai-staging \
  --from-literal=jwt-secret=$JWT_SECRET \
  --from-literal=db-host=$DB_HOST \
  --from-literal=db-password=$DB_PASSWORD \
  --from-literal=openai-api-key=$OPENAI_API_KEY

# Verify (data will be base64 encoded)
kubectl get secret app-secrets -n legal-ai-staging -o yaml
```

### Step 5: Update Image Tag in Kustomization

```bash
# Edit k8s/overlays/staging/kustomization.yaml
cd k8s/overlays/staging

# Update images section
cat >> kustomization.yaml <<EOF
images:
- name: legal-ai-assistant
  newName: ghcr.io/your-org/legal-ai-assistant
  newTag: v1.0.0
EOF
```

### Step 6: Deploy to Staging

```bash
# Deploy all resources
kubectl apply -k k8s/overlays/staging

# Or use the helper script
./k8s/scripts/deploy-staging.sh

# Watch rollout
kubectl rollout status deployment/legal-ai-assistant -n legal-ai-staging
```

### Step 7: Configure Ingress DNS

```bash
# Get LoadBalancer external IP
kubectl get svc -n legal-ai-staging legal-ai-assistant

# Output example:
# NAME                   TYPE           EXTERNAL-IP      PORT(S)
# legal-ai-assistant     LoadBalancer   20.120.45.123    80:30123/TCP

# Create DNS A record:
# staging.legal-ai.example.com → 20.120.45.123
```

### Step 8: Verify Deployment

```bash
# Wait for pods to be ready
kubectl wait --for=condition=ready pod -l app=legal-ai-assistant -n legal-ai-staging --timeout=300s

# Check health via Ingress
curl https://staging.legal-ai.example.com/actuator/health

# Check HPA status
kubectl get hpa -n legal-ai-staging

# Check PDB
kubectl get pdb -n legal-ai-staging
```

**Success Criteria**:
- ✅ Deployment shows 2/2 ready replicas
- ✅ External LoadBalancer IP assigned
- ✅ DNS resolves to LoadBalancer IP
- ✅ HTTPS health check returns `{"status":"UP"}`
- ✅ HPA shows current/target metrics
- ✅ PDB allows minimum 1 available pod

---

## Production Deployment

### Prerequisites
- Production Kubernetes cluster provisioned with HA configuration
- Production container registry with image scanning
- Managed PostgreSQL database (RDS/Azure Database/Cloud SQL) with:
  - Multi-AZ deployment
  - Automated backups enabled
  - pgvector extension installed
- TLS certificate for production domain
- Monitoring and alerting configured

### Step 1: Pre-Deployment Checklist

- [ ] All staging tests passed
- [ ] Database migrations tested in staging
- [ ] Performance testing completed
- [ ] Security scan of container image passed
- [ ] Rollback plan documented
- [ ] On-call engineer available
- [ ] Stakeholders notified of deployment window

### Step 2: Configure kubectl for Production

```bash
# Use production cluster context
kubectl config use-context legal-ai-production

# Verify correct cluster
kubectl cluster-info
kubectl get nodes
```

### Step 3: Create Production Namespace and Secrets

```bash
# Create namespace
kubectl create namespace legal-ai-prod

# Create secrets from secure vault (example with AWS Secrets Manager)
AWS_REGION=us-east-1

JWT_SECRET=$(aws secretsmanager get-secret-value --secret-id legal-ai/prod/jwt-secret --region $AWS_REGION --query SecretString --output text)
DB_PASSWORD=$(aws secretsmanager get-secret-value --secret-id legal-ai/prod/db-password --region $AWS_REGION --query SecretString --output text)
OPENAI_KEY=$(aws secretsmanager get-secret-value --secret-id legal-ai/prod/openai-key --region $AWS_REGION --query SecretString --output text)

kubectl create secret generic app-secrets -n legal-ai-prod \
  --from-literal=jwt-secret="$JWT_SECRET" \
  --from-literal=db-password="$DB_PASSWORD" \
  --from-literal=openai-api-key="$OPENAI_KEY"
```

### Step 4: Deploy with Blue-Green Strategy (Optional)

```bash
# Option A: Standard rolling update
kubectl apply -k k8s/overlays/production

# Option B: Blue-green deployment (manual)
# 1. Deploy new version with different label (green)
kubectl apply -f k8s/overlays/production/deployment-green.yaml

# 2. Wait for green pods to be ready
kubectl wait --for=condition=ready pod -l version=green -n legal-ai-prod

# 3. Update service selector to point to green
kubectl patch svc legal-ai-assistant -n legal-ai-prod -p '{"spec":{"selector":{"version":"green"}}}'

# 4. Monitor for issues (keep blue running for quick rollback)
# 5. If stable, delete blue deployment
```

### Step 5: Configure Production Ingress with TLS

```bash
# Ensure cert-manager is installed
kubectl get pods -n cert-manager

# Apply ingress with TLS
kubectl apply -f k8s/overlays/production/ingress.yaml

# Verify certificate issuance
kubectl get certificate -n legal-ai-prod
kubectl describe certificate legal-ai-tls -n legal-ai-prod
```

### Step 6: Configure DNS

```bash
# Get LoadBalancer external IP
kubectl get svc -n legal-ai-prod legal-ai-assistant

# Create DNS A record:
# legal-ai.example.com → <EXTERNAL_IP>
```

### Step 7: Verify Production Deployment

```bash
# Check deployment status
kubectl get deployment -n legal-ai-prod
kubectl rollout status deployment/legal-ai-assistant -n legal-ai-prod

# Verify pods across nodes (HA)
kubectl get pods -n legal-ai-prod -o wide

# Check HPA
kubectl get hpa -n legal-ai-prod legal-ai-assistant-hpa

# Test health endpoint
curl https://legal-ai.example.com/actuator/health

# Test authentication
curl -X POST https://legal-ai.example.com/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"test"}'
```

### Step 8: Monitor Initial Traffic

```bash
# Watch pod logs
kubectl logs -n legal-ai-prod -l app=legal-ai-assistant -f --tail=100

# Monitor resource usage
kubectl top pods -n legal-ai-prod

# Watch HPA scaling
watch kubectl get hpa -n legal-ai-prod
```

### Step 9: Load Testing (Optional)

```bash
# Run load test to verify auto-scaling
# Example with Apache Bench
ab -n 10000 -c 100 https://legal-ai.example.com/actuator/health

# Monitor HPA response
kubectl get hpa -n legal-ai-prod -w

# Expected: Pods scale from 2 → 10 as CPU reaches 70%
```

**Success Criteria**:
- ✅ Deployment completes with zero downtime
- ✅ All pods distributed across multiple nodes
- ✅ HTTPS health check returns UP status
- ✅ HPA successfully scales under load (2 → 10 pods)
- ✅ Response time <500ms for 100+ concurrent users
- ✅ No error logs in application
- ✅ Database connections healthy
- ✅ TLS certificate valid and auto-renewing

---

## Verification and Testing

### Health Checks

```bash
# Basic health
curl http://localhost:8080/actuator/health

# Detailed health (requires authentication)
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin"}' | jq -r '.accessToken')

curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/actuator/health
```

### Database Connectivity

```bash
# Test database from application pod
kubectl exec -n legal-ai-prod -it legal-ai-assistant-xxx -- \
  curl http://localhost:8080/actuator/health

# Check database directly (if using StatefulSet)
kubectl exec -n legal-ai-dev postgres-0 -- \
  psql -U postgres -d legal_ai -c "SELECT COUNT(*) FROM app_users;"
```

### Auto-Scaling Test

```bash
# Generate load
kubectl run -n legal-ai-prod load-generator --image=busybox --restart=Never -- \
  /bin/sh -c "while true; do wget -q -O- http://legal-ai-assistant/actuator/health; done"

# Watch HPA scale up
watch kubectl get hpa -n legal-ai-prod

# Clean up
kubectl delete pod load-generator -n legal-ai-prod
```

### Rolling Update Test

```bash
# Update image to new version
kubectl set image deployment/legal-ai-assistant \
  legal-ai-assistant=legal-ai-assistant:v1.1.0 \
  -n legal-ai-prod

# Watch rolling update with zero downtime
kubectl rollout status deployment/legal-ai-assistant -n legal-ai-prod

# Verify PDB prevented disruption
kubectl describe pdb legal-ai-assistant-pdb -n legal-ai-prod
```

---

## Common Operations

### Update Configuration (ConfigMap)

```bash
# Edit ConfigMap
kubectl edit configmap app-config -n legal-ai

# Trigger rolling restart to pick up changes
./k8s/scripts/update-config.sh legal-ai
```

### Rollback Deployment

```bash
# Rollback to previous ReplicaSet
kubectl rollout undo deployment/legal-ai-assistant -n legal-ai

# Or use the production helper
./k8s/scripts/deploy-production.sh --rollback
```

### Update ConfigMap

```bash
# Edit configuration
kubectl edit configmap app-config -n legal-ai-prod

# Trigger rolling restart
kubectl rollout restart deployment/legal-ai-assistant -n legal-ai-prod

# Monitor restart
kubectl rollout status deployment/legal-ai-assistant -n legal-ai-prod
```

### Scale Manually

```bash
# Scale to specific replica count
kubectl scale deployment legal-ai-assistant --replicas=5 -n legal-ai-prod

# Note: HPA will override manual scaling
```

### View Logs

```bash
# All pods
kubectl logs -n legal-ai-prod -l app=legal-ai-assistant --tail=100

# Specific pod
kubectl logs -n legal-ai-prod legal-ai-assistant-xxx

# Follow logs
kubectl logs -n legal-ai-prod -l app=legal-ai-assistant -f
```

### Rollback Deployment

```bash
# View rollout history
kubectl rollout history deployment/legal-ai-assistant -n legal-ai-prod

# Rollback to previous version
kubectl rollout undo deployment/legal-ai-assistant -n legal-ai-prod

# Rollback to specific revision
kubectl rollout undo deployment/legal-ai-assistant --to-revision=3 -n legal-ai-prod
```

### Clean Up

```bash
# Delete all resources in namespace
kubectl delete -k k8s/overlays/local

# Or delete namespace (cascade deletes all resources)
kubectl delete namespace legal-ai-dev
```

---

## Troubleshooting

### Pods Not Starting

```bash
# Check pod status
kubectl get pods -n legal-ai-prod

# Describe pod for events
kubectl describe pod legal-ai-assistant-xxx -n legal-ai-prod

# Common issues:
# - ImagePullBackOff: Image not found in registry
# - CrashLoopBackOff: Application failing startup probe
# - Pending: Insufficient resources or PVC not bound
```

### Health Probe Failures

Startup, liveness, and readiness probes are configured to allow up to 180s startup time and quick removal from service endpoints on readiness failure. If pods restart during initialization, check startup probe timing and application logs.

```bash
# Check probe configuration
kubectl describe pod legal-ai-assistant-xxx -n legal-ai-prod | grep -A 10 Liveness

# Test health endpoint from inside pod
kubectl exec -n legal-ai-prod legal-ai-assistant-xxx -- \
  curl -f http://localhost:8080/actuator/health/liveness

# Check application logs for errors
kubectl logs -n legal-ai-prod legal-ai-assistant-xxx --tail=200
```

### Database Connection Issues

```bash
# Verify secret exists and is correct
kubectl get secret app-secrets -n legal-ai-prod -o yaml

# Check ConfigMap database URL
kubectl get configmap app-config -n legal-ai-prod -o yaml

# Test database connectivity from pod
kubectl exec -n legal-ai-prod legal-ai-assistant-xxx -- \
  nc -zv postgres 5432
```

### HPA Not Scaling

```bash
# Check metrics-server is running
kubectl get pods -n kube-system | grep metrics-server

# View HPA status
kubectl describe hpa legal-ai-assistant-hpa -n legal-ai-prod

# Check pod metrics are available
kubectl top pods -n legal-ai-prod

# Common issues:
# - metrics-server not installed
# - Resource requests not defined
# - CPU usage below threshold
```

### Ingress Not Accessible

```bash
# Check ingress status
kubectl get ingress -n legal-ai-prod
kubectl describe ingress legal-ai-ingress -n legal-ai-prod

# Verify ingress controller is running
kubectl get pods -n ingress-nginx

# Check service endpoints
kubectl get endpoints legal-ai-assistant -n legal-ai-prod

# Test from ingress controller
kubectl exec -n ingress-nginx nginx-ingress-controller-xxx -- \
  curl http://legal-ai-assistant.legal-ai-prod.svc.cluster.local/actuator/health
```

### Persistent Volume Issues

```bash
# Check PVC status
kubectl get pvc -n legal-ai-dev

# Describe PVC for binding issues
kubectl describe pvc postgres-data -n legal-ai-dev

# Common issues:
# - No storage class available
# - Insufficient storage quota
# - AccessMode mismatch
```

---

## Performance Tuning

### Optimize Resource Limits

```bash
# Monitor actual usage
kubectl top pods -n legal-ai-prod

# Adjust based on observed usage (edit deployment)
kubectl edit deployment legal-ai-assistant -n legal-ai-prod
```

### Tune HPA Behavior

```bash
# Adjust scale-up/scale-down behavior
kubectl edit hpa legal-ai-assistant-hpa -n legal-ai-prod

# Increase stabilization windows to prevent flapping
# Adjust CPU/memory thresholds based on traffic patterns
```

### Database Connection Pooling

```yaml
# Update ConfigMap with HikariCP tuning
data:
  SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE: "20"
  SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE: "5"
  SPRING_DATASOURCE_HIKARI_CONNECTION_TIMEOUT: "30000"
```

---

## Next Steps

After successful deployment:

1. **Set up monitoring**: Configure Prometheus and Grafana dashboards
2. **Configure alerts**: Create alerts for pod failures, high CPU, low disk space
3. **Implement GitOps**: Use ArgoCD or Flux for declarative deployments
4. **External Secrets**: Migrate to External Secrets Operator for secret management
5. **Service Mesh**: Consider Istio/Linkerd for advanced traffic management
6. **Backup Strategy**: Automate database backups and test restore procedures
7. **Disaster Recovery**: Document and test DR procedures
8. **Cost Optimization**: Right-size resources based on actual usage

---

## Reference Commands Summary

```bash
# Quick deployment
kubectl apply -k k8s/overlays/local        # Local
kubectl apply -k k8s/overlays/staging      # Staging
kubectl apply -k k8s/overlays/production   # Production

# Status checks
kubectl get all -n <namespace>
kubectl get pods -n <namespace>
kubectl get hpa -n <namespace>
kubectl rollout status deployment/legal-ai-assistant -n <namespace>

# Logs and debugging
kubectl logs -n <namespace> -l app=legal-ai-assistant --tail=100
kubectl describe pod <pod-name> -n <namespace>
kubectl exec -n <namespace> -it <pod-name> -- /bin/bash

# Updates and rollbacks
kubectl rollout restart deployment/legal-ai-assistant -n <namespace>
kubectl rollout undo deployment/legal-ai-assistant -n <namespace>
kubectl set image deployment/legal-ai-assistant legal-ai-assistant=<new-image>

# Cleanup
kubectl delete -k k8s/overlays/<environment>
kubectl delete namespace <namespace>
```
