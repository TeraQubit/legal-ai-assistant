# Data Model: Kubernetes Resources

**Feature**: 004-kubernetes-deployment
**Date**: 2026-02-02
**Purpose**: Document Kubernetes resource types, relationships, and configuration dependencies

## Overview

This document describes the Kubernetes resources required to deploy Legal AI Assistant, their relationships, and configuration dependencies. These are declarative YAML manifests that define the desired state of the application in Kubernetes.

## Resource Hierarchy

```
Namespace (legal-ai)
├── Application Resources
│   ├── Deployment (legal-ai-assistant)
│   │   └── Pod Template
│   │       └── Container (legal-ai-assistant)
│   │           ├── ConfigMap Mount → app-config
│   │           ├── Secret Mount → app-secrets
│   │           ├── Liveness Probe → /actuator/health/liveness
│   │           ├── Readiness Probe → /actuator/health/readiness
│   │           └── Startup Probe → /actuator/health/liveness
│   ├── Service (legal-ai-assistant)
│   │   └── Selector → app: legal-ai-assistant
│   ├── HorizontalPodAutoscaler
│   │   └── ScaleTargetRef → Deployment/legal-ai-assistant
│   ├── PodDisruptionBudget
│   │   └── Selector → app: legal-ai-assistant
│   ├── ConfigMap (app-config)
│   └── Secret (app-secrets)
│
├── Database Resources
│   ├── StatefulSet (postgres)
│   │   └── Pod Template
│   │       └── Container (postgres)
│   │           ├── ConfigMap Mount → postgres-config
│   │           ├── Secret Mount → postgres-secrets
│   │           └── Volume Mount → postgres-data (PVC)
│   ├── Service (postgres)
│   │   └── Selector → app: postgres
│   ├── PersistentVolumeClaim (postgres-data)
│   ├── ConfigMap (postgres-config)
│   └── Secret (postgres-secrets)
│
├── Network Resources
│   ├── Ingress (legal-ai-ingress)
│   │   └── Backend → Service/legal-ai-assistant:8080
│   └── NetworkPolicy (allow-app-to-db)
│       ├── PodSelector → app: legal-ai-assistant
│       └── Egress → app: postgres
│
└── RBAC Resources
    ├── ServiceAccount (legal-ai-sa)
    ├── Role (legal-ai-role)
    └── RoleBinding (legal-ai-rolebinding)
```

## Core Resource Definitions

### 1. Namespace

**Purpose**: Logical isolation for Legal AI Assistant resources

**Attributes**:
- `name`: Environment-specific (legal-ai-dev, legal-ai-staging, legal-ai-prod)
- `labels`: Environment tags for organization

**Relationships**:
- Contains: All other resources
- Scope: Provides resource quotas and network policy boundaries

---

### 2. Deployment (Application)

**Purpose**: Manages stateless application pods with declarative updates

**Key Attributes**:
- `replicas`: Number of pod instances (managed by HPA, default 2)
- `strategy`: RollingUpdate with maxSurge: 1, maxUnavailable: 0
- `selector.matchLabels`: `app: legal-ai-assistant`

**Pod Template Spec**:
```yaml
containers:
- name: legal-ai-assistant
  image: legal-ai-assistant:latest
  ports:
  - containerPort: 8080
    name: http
  resources:
    requests:
      memory: "2Gi"
      cpu: "1000m"
    limits:
      memory: "2Gi"
      cpu: "4000m"
  env:
  - name: SPRING_PROFILES_ACTIVE
    value: "kubernetes"
  envFrom:
  - configMapRef:
      name: app-config
  - secretRef:
      name: app-secrets
  livenessProbe: [see health probes section]
  readinessProbe: [see health probes section]
  startupProbe: [see health probes section]
```

**Relationships**:
- Manages: Pods (creates/updates/deletes based on replica count)
- References: ConfigMap (app-config), Secret (app-secrets)
- Targeted by: Service (label selector), HPA (scale target), PDB (disruption budget)

**State Transitions**:
1. Created → Rolling out (new ReplicaSet created)
2. Rolling out → Available (pods pass readiness probes)
3. Updated → Rolling update (old pods terminated gradually)
4. Scaled → HPA adjusts replica count

---

### 3. Service (Application)

**Purpose**: Stable network endpoint for accessing application pods

**Types by Environment**:
- **Local**: NodePort (accessible via localhost:30080)
- **Staging/Production**: LoadBalancer (cloud provider assigns external IP)

**Key Attributes**:
```yaml
type: LoadBalancer  # or NodePort for local
selector:
  app: legal-ai-assistant
ports:
- name: http
  port: 80
  targetPort: 8080
  protocol: TCP
```

**Relationships**:
- Selects: Pods with label `app: legal-ai-assistant`
- Referenced by: Ingress (backend service), NetworkPolicy (ingress source)
- Load balances: Traffic across all ready pods (readiness probe = true)

**Behavior**:
- Automatically removes pods from endpoints when readiness probe fails
- Distributes traffic using round-robin (default) or session affinity
- Creates external LoadBalancer in cloud environments

---

### 4. ConfigMap (app-config)

**Purpose**: Store non-sensitive application configuration

**Data Structure**:
```yaml
data:
  SPRING_PROFILES_ACTIVE: "kubernetes"
  SPRING_DATASOURCE_URL: "jdbc:postgresql://postgres:5432/legal_ai"
  SPRING_DATASOURCE_USERNAME: "postgres"
  JWT_EXPIRATION_MS: "3600000"
  OPENAI_MODEL: "gpt-4o"
  LOG_LEVEL: "INFO"
```

**Relationships**:
- Mounted by: Deployment pods (as environment variables via envFrom)
- Updated: Triggers rolling restart when changed (via deployment annotation)

**Validation Rules**:
- Keys must be valid environment variable names
- Values must be strings
- Size limit: 1MB total

---

### 5. Secret (app-secrets)

**Purpose**: Store sensitive credentials (encrypted at rest)

**Data Structure**:
```yaml
type: Opaque
stringData:  # Auto base64 encoded by kubectl
  JWT_SECRET: "your-256-bit-secret-key"
  SPRING_DATASOURCE_PASSWORD: "secure-db-password"
  OPENAI_API_KEY: "sk-..."
  ANTHROPIC_API_KEY: "sk-ant-..."
  GOOGLE_AI_GEMINI_API_KEY: "AI..."
```

**Relationships**:
- Mounted by: Deployment pods (as environment variables via envFrom)
- Created by: create-secrets.sh script (never committed to git)

**Security Constraints**:
- Never commit to version control (use .template files)
- Encrypted at rest in etcd
- Access controlled via RBAC
- Rotation requires pod restart

---

### 6. HorizontalPodAutoscaler (HPA)

**Purpose**: Automatically scale application pods based on resource utilization

**Key Attributes**:
```yaml
scaleTargetRef:
  apiVersion: apps/v1
  kind: Deployment
  name: legal-ai-assistant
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
```

**Relationships**:
- Manages: Deployment replica count
- Monitors: Pod CPU/memory metrics (via metrics-server)
- Respects: PodDisruptionBudget during scale-down

**Behavior**:
- Evaluates metrics every 15 seconds (default)
- Scale-up: Aggressive (50% increase or 2 pods, whichever is greater)
- Scale-down: Conservative (10% decrease every 2 minutes)
- Stabilization windows prevent flapping

---

### 7. PodDisruptionBudget (PDB)

**Purpose**: Ensure minimum availability during voluntary disruptions

**Key Attributes**:
```yaml
minAvailable: 1  # or maxUnavailable: 1
selector:
  matchLabels:
    app: legal-ai-assistant
```

**Relationships**:
- Protects: Pods matching selector
- Constrains: kubectl drain, cluster upgrades, HPA scale-down

**Behavior**:
- Blocks voluntary evictions if budget would be violated
- Does not prevent involuntary disruptions (node failures)
- Works with HPA to prevent scaling below minAvailable

---

### 8. StatefulSet (Database)

**Purpose**: Manage stateful PostgreSQL database with stable identity

**Key Attributes**:
```yaml
serviceName: postgres  # Headless service for stable network identity
replicas: 1            # Single instance (HA via managed DB in production)
volumeClaimTemplates:
- metadata:
    name: postgres-data
  spec:
    accessModes: ["ReadWriteOnce"]
    resources:
      requests:
        storage: 20Gi
```

**Pod Template Spec**:
```yaml
containers:
- name: postgres
  image: pgvector/pgvector:pg16
  ports:
  - containerPort: 5432
    name: postgresql
  env:
  - name: POSTGRES_DB
    value: legal_ai
  envFrom:
  - configMapRef:
      name: postgres-config
  - secretRef:
      name: postgres-secrets
  volumeMounts:
  - name: postgres-data
    mountPath: /var/lib/postgresql/data
```

**Relationships**:
- Manages: Pods with stable ordinal names (postgres-0)
- Creates: PersistentVolumeClaims (one per replica)
- Referenced by: Service (postgres), NetworkPolicy (egress target)

**State Transitions**:
- Created → Pending (PVC bound)
- Pending → Running (pod scheduled, volume mounted)
- Updated → Rolling update (pods updated one at a time)

**Note**: Use only for local/dev environments. Production should use managed databases.

---

### 9. PersistentVolumeClaim (PVC)

**Purpose**: Request persistent storage for database data

**Key Attributes**:
```yaml
accessModes:
- ReadWriteOnce  # Single node read-write access
resources:
  requests:
    storage: 20Gi
storageClassName: standard  # Cloud provider default or manual class
```

**Relationships**:
- Bound to: PersistentVolume (dynamically provisioned by cloud provider)
- Mounted by: StatefulSet pods
- Lifecycle: Independent of pods (data persists after pod deletion)

**Storage Classes by Cloud**:
- **AWS**: gp3 (general purpose SSD)
- **Azure**: managed-csi (Azure Disk)
- **GCP**: standard-rwo (persistent disk)
- **Local (minikube/kind)**: standard (hostPath)

---

### 10. Ingress

**Purpose**: HTTP/HTTPS routing and TLS termination

**Key Attributes**:
```yaml
ingressClassName: nginx
annotations:
  cert-manager.io/cluster-issuer: letsencrypt-prod
  nginx.ingress.kubernetes.io/rate-limit: "100"
spec:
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
            port:
              number: 80
```

**Relationships**:
- Routes to: Service (legal-ai-assistant)
- Creates: TLS Secret (via cert-manager)
- Requires: Ingress Controller (nginx-ingress)

**Behavior**:
- Terminates TLS at ingress (backend communication over HTTP)
- Applies rate limiting, authentication, custom headers
- Supports path-based and host-based routing

---

### 11. NetworkPolicy

**Purpose**: Define network isolation and allowed communication paths

**Pattern: App to Database**:
```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: allow-app-to-db
spec:
  podSelector:
    matchLabels:
      app: legal-ai-assistant
  policyTypes:
  - Egress
  egress:
  - to:
    - podSelector:
        matchLabels:
          app: postgres
    ports:
    - protocol: TCP
      port: 5432
  - to:  # Allow DNS
    - namespaceSelector:
        matchLabels:
          name: kube-system
    ports:
    - protocol: UDP
      port: 53
  - to: []  # Allow external APIs (OpenAI, Claude, Gemini)
    ports:
    - protocol: TCP
      port: 443
```

**Relationships**:
- Applies to: Pods matching podSelector
- Allows: Specific ingress/egress traffic
- Default: Deny all traffic not explicitly allowed

**Behavior**:
- AND logic between multiple NetworkPolicies
- Empty podSelector matches all pods in namespace
- Requires CNI plugin support (Calico, Cilium, etc.)

---

### 12. RBAC Resources

**Purpose**: Define service account permissions

**ServiceAccount**:
```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: legal-ai-sa
```

**Role (Namespace-scoped)**:
```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: legal-ai-role
rules:
- apiGroups: [""]
  resources: ["configmaps", "secrets"]
  verbs: ["get", "list"]  # Read-only access
```

**RoleBinding**:
```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: legal-ai-rolebinding
roleRef:
  apiGroup: rbac.authorization.k8s.io
  kind: Role
  name: legal-ai-role
subjects:
- kind: ServiceAccount
  name: legal-ai-sa
```

**Relationships**:
- ServiceAccount: Assigned to Deployment pods
- Role: Defines permissions
- RoleBinding: Links ServiceAccount to Role

**Use Case**: Application needs to read ConfigMaps/Secrets for dynamic configuration reload (future enhancement).

---

## Resource Dependencies

### Creation Order (Critical Path)

1. **Namespace** (must exist first)
2. **ConfigMaps and Secrets** (referenced by pods)
3. **PersistentVolumeClaims** (must be bound before pods start)
4. **Services** (DNS entries created before pods)
5. **Deployments/StatefulSets** (create pods)
6. **HPA and PDB** (manage existing deployments)
7. **Ingress** (routes to existing services)
8. **NetworkPolicy** (applies to existing pods)

### Deletion Order (Clean Removal)

1. **Ingress** (stop external traffic)
2. **HPA** (prevent auto-scaling)
3. **Deployments/StatefulSets** (delete pods)
4. **Services** (remove network endpoints)
5. **PersistentVolumeClaims** (optional: delete data)
6. **ConfigMaps and Secrets**
7. **RBAC Resources**
8. **Namespace** (cascade deletes remaining resources)

---

## Environment-Specific Variations

| Resource | Local (Dev) | Staging | Production |
|----------|-------------|---------|------------|
| **Deployment replicas** | 1 (manual) | 2 | 2-10 (HPA) |
| **Service type** | NodePort | LoadBalancer | LoadBalancer |
| **Ingress TLS** | Self-signed | Let's Encrypt | Let's Encrypt |
| **Database** | StatefulSet | Managed DB | Managed DB |
| **Resource requests** | 1Gi / 500m | 1.5Gi / 750m | 2Gi / 1000m |
| **Resource limits** | 1Gi / 2000m | 1.5Gi / 3000m | 2Gi / 4000m |
| **HPA minReplicas** | N/A | 2 | 2 |
| **PDB minAvailable** | N/A | 1 | 1 |
| **NetworkPolicy** | Disabled | Enabled | Enabled |

---

## Configuration Update Patterns

### Rolling Restart for ConfigMap/Secret Changes

```bash
# Update ConfigMap
kubectl edit configmap app-config

# Trigger rolling restart
kubectl rollout restart deployment/legal-ai-assistant

# Monitor rollout
kubectl rollout status deployment/legal-ai-assistant
```

### Zero-Downtime Deployment Update

```bash
# Update image tag
kubectl set image deployment/legal-ai-assistant \
  legal-ai-assistant=legal-ai-assistant:v1.2.0

# Monitor with PDB ensuring minAvailable
kubectl rollout status deployment/legal-ai-assistant
```

### Database Migration (Init Container Pattern)

```yaml
initContainers:
- name: flyway-migrations
  image: legal-ai-assistant:latest
  command: ["./mvnw", "flyway:migrate"]
  envFrom:
  - secretRef:
      name: app-secrets
```

---

## Monitoring and Observability

### Health Check Endpoints

- **Liveness**: `/actuator/health/liveness` (pod restart on failure)
- **Readiness**: `/actuator/health/readiness` (service endpoint removal on failure)
- **Metrics**: `/actuator/prometheus` (HPA and monitoring)

### Key Metrics

- **Pod CPU/Memory**: `kubectl top pods`
- **HPA Status**: `kubectl get hpa`
- **Deployment Status**: `kubectl rollout status deployment/legal-ai-assistant`
- **PVC Usage**: `kubectl exec postgres-0 -- df -h /var/lib/postgresql/data`

---

## Validation Rules

1. **Resource naming**: Must match `[a-z0-9]([-a-z0-9]*[a-z0-9])?`
2. **Label selectors**: Must be consistent across Deployment, Service, HPA, PDB
3. **Secret references**: Must exist before pod creation
4. **PVC binding**: Must complete before StatefulSet becomes ready
5. **Health probes**: Must use correct endpoint paths and ports
6. **Resource limits**: Memory limits must equal requests (guaranteed QoS)
7. **HPA targets**: Must reference existing Deployment
8. **Ingress backend**: Must reference existing Service

---

## Summary

This data model defines **15 core Kubernetes resource types** organized into:
- **Application tier**: Deployment, Service, HPA, PDB, ConfigMap, Secret
- **Database tier**: StatefulSet, Service, PVC, ConfigMap, Secret (local only)
- **Network tier**: Ingress, NetworkPolicy
- **Security tier**: ServiceAccount, Role, RoleBinding

All resources follow declarative configuration patterns and can be managed via Kustomize overlays for environment-specific customization.
