# Research: Kubernetes Deployment Best Practices

**Feature**: 004-kubernetes-deployment
**Date**: 2026-02-02
**Context**: Legal AI Assistant (Spring Boot 3.5.9, Java 25, PostgreSQL 16 + pgvector)

## 1. Resource Configuration (CPU/Memory)

### Decision

**Development:**
```yaml
resources:
  requests:
    memory: "1Gi"
    cpu: "500m"
  limits:
    memory: "1Gi"
    cpu: "2000m"
```

**Production:**
```yaml
resources:
  requests:
    memory: "2Gi"
    cpu: "1000m"
  limits:
    memory: "2Gi"
    cpu: "4000m"
```

### Rationale

- **Memory limits = requests**: Prevents OOMKilled issues and ensures predictable JVM behavior (guaranteed QoS)
- **CPU limits 4x higher than requests**: Accommodates Java startup overhead (JVM initialization, Spring context, AI model loading)
- **2Gi production memory**: Required for JVM heap (~1.5Gi) + metaspace + Spring AI operations + pgvector
- **JVM tuning**: Use `-XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0 -XX:+UseContainerSupport`

### Alternatives Considered

- **Lower memory (512Mi-1Gi)**: Insufficient for AI workloads and vector operations
- **Equal CPU requests/limits**: Causes 3+ minute startup delays and probe failures
- **Higher memory limits than requests**: Risk of node overcommitment and OOMKilled pods

---

## 2. Horizontal Pod Autoscaler (HPA)

### Decision

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
spec:
  minReplicas: 2
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  behavior:
    scaleUp:
      stabilizationWindowSeconds: 60
      policies:
      - type: Percent
        value: 50
        periodSeconds: 60
      - type: Pods
        value: 2
        periodSeconds: 60
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
      - type: Percent
        value: 10
        periodSeconds: 120
```

### Rationale

- **minReplicas: 2**: High availability and zero-downtime deployments
- **CPU threshold: 70%**: Conservative due to 3-minute startup time; new pods arrive too late for spikes
- **Memory threshold: 80%**: Higher because Java memory usage is stable after init
- **Scale-up aggressive (50%/2 pods)**: Handles sudden document analysis traffic spikes
- **Scale-down conservative (10% every 2min)**: Prevents flapping during temporary lulls

### Alternatives Considered

- **minReplicas: 1**: Risk of downtime during deployments
- **Higher CPU threshold (85-90%)**: Degrades user experience before scaling triggers
- **Custom metrics (HTTP req/sec)**: Requires Prometheus + adapter; defer to later enhancement

---

## 3. Database Strategy

### Decision

**Use Managed Cloud Database** (AWS RDS PostgreSQL, Azure Database for PostgreSQL, Google Cloud SQL)

### Rationale

- **pgvector support**: All major cloud providers support PostgreSQL 16+ with pgvector extension
- **Operational simplicity**: Eliminates need for backup automation, failover configuration, patch management
- **High availability**: Multi-AZ deployment with automatic failover
- **Compliance**: SOC 2, HIPAA certifications critical for legal industry
- **Cost efficiency**: Staff time for StatefulSet management exceeds managed database costs
- **Disaster recovery**: Automated backups with point-in-time recovery (7-35 days retention)

### Alternatives Considered

- **StatefulSet with CloudNativePG operator**: Viable but requires deep Kubernetes + PostgreSQL expertise
- **Use case for StatefulSet**: Multi-region active-active replication or >100TB scale
- **Local development**: Use StatefulSet for minikube/kind (acceptable trade-off)

### Implementation Notes

- Development/local: StatefulSet with PVC (for simplicity)
- Staging/Production: Managed database with connection string in Secret

---

## 4. Health Probes Configuration

### Decision

```yaml
startupProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 5
  periodSeconds: 5
  timeoutSeconds: 3
  failureThreshold: 36  # 180s total (3 minutes)

livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 90
  periodSeconds: 10
  timeoutSeconds: 5
  failureThreshold: 3  # 30s grace period

readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  initialDelaySeconds: 30
  periodSeconds: 5
  timeoutSeconds: 3
  failureThreshold: 3  # 15s grace period
```

### Rationale

- **Startup probe protects liveness**: Allows 3 minutes for Spring Boot + AI initialization + Flyway migrations
- **Spring Boot Actuator integration**: `/actuator/health/liveness` and `/actuator/health/readiness` endpoints built-in
- **Liveness detects deadlocks**: 10s interval checks for JVM hangs, infinite loops, OOM
- **Readiness for traffic management**: 5s interval quickly removes unhealthy pods from service endpoints
- **Application loads**: Spring context, JPA, Flyway, Security, Spring AI providers (OpenAI, Claude, Gemini)

### Alternatives Considered

- **No startup probe**: Would require `initialDelaySeconds: 180` on liveness, delaying restart of broken pods
- **Shorter startup timeout (60s)**: Insufficient for Spring Boot with AI and database migrations
- **TCP probes**: Less informative than HTTP probes with actuator health indicators

### Required Application Configuration

```properties
management.endpoint.health.probes.enabled=true
management.health.livenessState.enabled=true
management.health.readinessState.enabled=true
```

---

## 5. Local Development Environment

### Decision

**Docker Desktop Kubernetes for developers, kind for CI/CD**

### Rationale

**Docker Desktop Kubernetes:**
- Already installed by Java developers
- Built images immediately available in-cluster (no registry push/pull)
- Single-click enable in settings
- Seamless integration with existing docker-compose.yml workflow
- Sufficient for testing Kubernetes manifests

**kind (Kubernetes IN Docker) for CI/CD:**
- Fast cluster creation (~20s)
- Lightweight (~500MB RAM per node)
- Perfect for GitHub Actions workflows
- Multi-node testing capability
- Easy to script and automate

### Alternatives Considered

- **minikube**: Slower startup, more overhead; better for beginners than Java devs
- **k3s/k3d**: Adds another tool; kind is sufficient
- **Remote dev cluster**: Expensive and slower feedback loop

### Implementation

**Developer Setup (Docker Desktop):**
```bash
# Enable Kubernetes in Docker Desktop Settings → Kubernetes → Enable
kubectl cluster-info
kubectl apply -k k8s/overlays/local
```

**CI/CD Setup (kind):**
```yaml
# .github/workflows/k8s-test.yml
- uses: helm/kind-action@v1.8.0
  with:
    cluster_name: legal-ai-test
- run: |
    kind load docker-image legal-ai-assistant:${{ github.sha }}
    kubectl apply -k k8s/overlays/local
    kubectl wait --for=condition=ready pod -l app=legal-ai-assistant --timeout=300s
```

---

## 6. Ingress Controller

### Decision

**Nginx Ingress Controller** (standard across clouds)

### Rationale

- **Cloud-agnostic**: Works identically on AKS, EKS, GKE, and local clusters
- **Feature-rich**: Path/host routing, TLS termination, rate limiting, authentication
- **Well-documented**: Extensive community resources and examples
- **cert-manager integration**: Automatic TLS certificate management
- **Local development**: Easy to install via `kubectl apply -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/...`

### Alternatives Considered

- **Cloud provider ingress** (ALB, Azure Application Gateway): Vendor lock-in, different configs per cloud
- **Traefik**: Good alternative but less common in enterprise Java shops
- **Istio/Linkerd**: Overkill for this MVP; defer service mesh to later

### Configuration Pattern

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  annotations:
    cert-manager.io/cluster-issuer: letsencrypt-prod
spec:
  ingressClassName: nginx
  tls:
  - hosts:
    - legal-ai.example.com
    secretName: legal-ai-tls
  rules:
  - host: legal-ai.example.com
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: legal-ai-assistant
            port: 8080
```

---

## 7. Network Security

### Decision

**NetworkPolicy for service isolation**

### Rationale

- **Defense in depth**: Limit blast radius of compromised pods
- **Compliance**: Legal industry requires network segmentation
- **Zero-trust architecture**: Explicit allow-list approach

### Pattern

```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: legal-ai-assistant-netpol
spec:
  podSelector:
    matchLabels:
      app: legal-ai-assistant
  policyTypes:
  - Ingress
  - Egress
  ingress:
  - from:
    - namespaceSelector:
        matchLabels:
          name: ingress-nginx
    ports:
    - protocol: TCP
      port: 8080
  egress:
  - to:
    - podSelector:
        matchLabels:
          app: postgres
    ports:
    - protocol: TCP
      port: 5432
  - to:  # Allow external API calls (OpenAI, Claude, Gemini)
    - namespaceSelector: {}
    ports:
    - protocol: TCP
      port: 443
```

### Alternatives Considered

- **No NetworkPolicy**: Security through obscurity; unacceptable for legal industry
- **Service mesh (Istio)**: More comprehensive but higher complexity; defer to later

---

## 8. Secrets Management

### Decision

**Kubernetes Secrets for MVP, External Secrets Operator for production enhancement**

### Rationale

**MVP (Kubernetes Secrets):**
- Built-in, no additional tools
- Sufficient for encrypted at-rest storage
- Easy integration with ConfigMaps

**Production Enhancement (External Secrets Operator):**
- Sync secrets from AWS Secrets Manager, Azure Key Vault, Google Secret Manager
- Automatic rotation
- Centralized secret management across services
- Audit trail

### Pattern

```bash
# Create secrets from environment variables (never commit)
kubectl create secret generic legal-ai-secrets \
  --from-literal=jwt-secret=$JWT_SECRET \
  --from-literal=db-password=$DB_PASSWORD \
  --from-literal=openai-api-key=$OPENAI_API_KEY \
  --dry-run=client -o yaml > k8s/base/app-secrets.yaml
```

### Alternatives Considered

- **Sealed Secrets**: Good for GitOps but requires additional controller
- **HashiCorp Vault**: Enterprise-grade but complex setup
- **Plain ConfigMaps**: Unacceptable for sensitive data

---

## Summary: Technology Stack Additions

| Component | Choice | Rationale |
|-----------|--------|-----------|
| **Orchestration** | Kubernetes 1.25+ | Industry standard, cloud-agnostic |
| **Manifest Tool** | Kustomize | Built into kubectl, simpler than Helm for this use case |
| **Local Dev** | Docker Desktop K8s | Zero additional setup for Java developers |
| **CI/CD** | kind | Fast, lightweight, GitHub Actions optimized |
| **Database** | Managed PostgreSQL | Operational simplicity, compliance, HA |
| **Ingress** | Nginx Ingress | Cloud-agnostic, feature-rich, well-documented |
| **Security** | NetworkPolicy | Built-in, zero-trust enforcement |
| **Secrets** | K8s Secrets → External Secrets | Start simple, enhance later |
| **Monitoring** | Spring Actuator + Prometheus (future) | Metrics for HPA and observability |

---

## Configuration Checklist

- [ ] Add JVM tuning flags to Dockerfile
- [ ] Enable actuator health probes in application.properties
- [ ] Configure HPA with 70% CPU, 80% memory targets
- [ ] Set resource requests/limits (1Gi/2Gi memory, 500m-1000m/2000m-4000m CPU)
- [ ] Configure startup probe with 180s timeout
- [ ] Use managed database for staging/production
- [ ] Install Nginx Ingress Controller in clusters
- [ ] Create NetworkPolicy for service isolation
- [ ] Generate secrets with create-secrets.sh script
- [ ] Document rollback procedure in quickstart.md
