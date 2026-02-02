# Kubernetes Deployment Architecture

## Resource Relationship Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              NAMESPACE: legal-ai                                 │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │                           EXTERNAL ACCESS                                │   │
│  │                                                                         │   │
│  │    Internet ──► Ingress (nginx) ──► Service (LoadBalancer/NodePort)    │   │
│  │                     │                        │                          │   │
│  │                     │ TLS termination        │ Port 80 → 8080          │   │
│  │                     ▼                        ▼                          │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │                        APPLICATION TIER                                  │   │
│  │                                                                         │   │
│  │  ┌─────────────┐    ┌─────────────┐    ┌─────────────┐                 │   │
│  │  │ Deployment  │◄───│     HPA     │    │     PDB     │                 │   │
│  │  │             │    │ (2-10 pods) │    │ minAvail: 1 │                 │   │
│  │  │  replicas   │    └─────────────┘    └─────────────┘                 │   │
│  │  │  managed    │           │                  │                         │   │
│  │  │  by HPA     │           │ scale based on   │ protect during          │   │
│  │  └──────┬──────┘           │ CPU 70%/Mem 80%  │ disruptions             │   │
│  │         │                  │                  │                         │   │
│  │         ▼                  ▼                  ▼                         │   │
│  │  ┌─────────────────────────────────────────────────────────────────┐   │   │
│  │  │                       Pod Template                               │   │   │
│  │  │                                                                 │   │   │
│  │  │  ┌─────────────────────────────────────────────────────────┐   │   │   │
│  │  │  │              Container: legal-ai-assistant               │   │   │   │
│  │  │  │                                                         │   │   │   │
│  │  │  │  Image: legal-ai-assistant:latest                       │   │   │   │
│  │  │  │  Port: 8080                                             │   │   │   │
│  │  │  │                                                         │   │   │   │
│  │  │  │  Resources:                                             │   │   │   │
│  │  │  │    Requests: 1Gi mem, 500m CPU (dev)                    │   │   │   │
│  │  │  │              2Gi mem, 1000m CPU (prod)                  │   │   │   │
│  │  │  │    Limits:   1Gi mem, 2000m CPU (dev)                   │   │   │   │
│  │  │  │              2Gi mem, 4000m CPU (prod)                  │   │   │   │
│  │  │  │                                                         │   │   │   │
│  │  │  │  Health Probes:                                         │   │   │   │
│  │  │  │    Startup:   /actuator/health/liveness (180s timeout)  │   │   │   │
│  │  │  │    Liveness:  /actuator/health/liveness (90s delay)     │   │   │   │
│  │  │  │    Readiness: /actuator/health/readiness (30s delay)    │   │   │   │
│  │  │  │                                                         │   │   │   │
│  │  │  │  Environment:                                           │   │   │   │
│  │  │  │    ConfigMapRef: app-config ────────────────────────┐   │   │   │   │
│  │  │  │    SecretRef:    app-secrets ───────────────────┐   │   │   │   │   │
│  │  │  │                                                 │   │   │   │   │   │
│  │  │  └─────────────────────────────────────────────────│───│───┘   │   │   │
│  │  │                                                    │   │       │   │   │
│  │  │  ServiceAccount: legal-ai-sa ──────────────────────│───│───┐   │   │   │
│  │  │                                                    │   │   │   │   │   │
│  │  └────────────────────────────────────────────────────│───│───│───┘   │   │
│  │                                                       │   │   │       │   │
│  └───────────────────────────────────────────────────────│───│───│───────┘   │
│                                                          │   │   │           │
│  ┌───────────────────────────────────────────────────────│───│───│───────┐   │
│  │                      CONFIGURATION                    │   │   │       │   │
│  │                                                       ▼   │   │       │   │
│  │  ┌─────────────────────────────────────┐              │   │   │       │   │
│  │  │          ConfigMap: app-config      │◄─────────────┘   │   │       │   │
│  │  │                                     │                  │   │       │   │
│  │  │  SPRING_PROFILES_ACTIVE: local      │                  │   │       │   │
│  │  │  SPRING_DATASOURCE_URL: jdbc:...    │                  │   │       │   │
│  │  │  SPRING_DATASOURCE_USERNAME: ...    │                  │   │       │   │
│  │  │  JWT_EXPIRATION_MS: 3600000         │                  │   │       │   │
│  │  │  LOG_LEVEL: DEBUG/INFO              │                  │   │       │   │
│  │  └─────────────────────────────────────┘                  │   │       │   │
│  │                                                           │   │       │   │
│  │  ┌─────────────────────────────────────┐                  │   │       │   │
│  │  │          Secret: app-secrets        │◄─────────────────┘   │       │   │
│  │  │          (generated at deploy)      │                      │       │   │
│  │  │                                     │                      │       │   │
│  │  │  JWT_SECRET: ***                    │                      │       │   │
│  │  │  SPRING_DATASOURCE_PASSWORD: ***    │                      │       │   │
│  │  │  OPENAI_API_KEY: ***                │                      │       │   │
│  │  │  ANTHROPIC_API_KEY: ***             │                      │       │   │
│  │  │  GOOGLE_AI_GEMINI_API_KEY: ***      │                      │       │   │
│  │  └─────────────────────────────────────┘                      │       │   │
│  │                                                               │       │   │
│  └───────────────────────────────────────────────────────────────│───────┘   │
│                                                                  │           │
│  ┌───────────────────────────────────────────────────────────────│───────┐   │
│  │                          RBAC                                 │       │   │
│  │                                                               ▼       │   │
│  │  ┌─────────────────┐    ┌─────────────────┐    ┌──────────────────┐  │   │
│  │  │ ServiceAccount  │◄───│   RoleBinding   │───►│      Role        │  │   │
│  │  │  legal-ai-sa    │    │                 │    │  legal-ai-role   │  │   │
│  │  └─────────────────┘    └─────────────────┘    │                  │  │   │
│  │                                                │  get, list, watch│  │   │
│  │                                                │  configmaps,     │  │   │
│  │                                                │  secrets         │  │   │
│  │                                                └──────────────────┘  │   │
│  └──────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
│  ┌──────────────────────────────────────────────────────────────────────┐   │
│  │                    DATABASE TIER (Local/Dev Only)                    │   │
│  │                                                                      │   │
│  │  ┌─────────────────┐    ┌─────────────────┐    ┌──────────────────┐ │   │
│  │  │  StatefulSet    │───►│     Service     │    │       PVC        │ │   │
│  │  │    postgres     │    │  postgres:5432  │    │   postgres-data  │ │   │
│  │  │                 │    │  (headless)     │    │      20Gi        │ │   │
│  │  │  replicas: 1    │    └─────────────────┘    └────────┬─────────┘ │   │
│  │  │                 │                                    │           │   │
│  │  │  Container:     │                                    │           │   │
│  │  │  pgvector/      │◄───────────────────────────────────┘           │   │
│  │  │  pgvector:pg16  │     Volume Mount: /var/lib/postgresql/data    │   │
│  │  │                 │                                                │   │
│  │  │  envFrom:       │                                                │   │
│  │  │  - postgres-    │                                                │   │
│  │  │    config       │                                                │   │
│  │  │  - postgres-    │                                                │   │
│  │  │    secrets      │                                                │   │
│  │  └─────────────────┘                                                │   │
│  │                                                                      │   │
│  │  Note: Production uses managed database (RDS/Cloud SQL/Azure DB)     │   │
│  │        PostgreSQL StatefulSet is removed in production overlay       │   │
│  └──────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
│  ┌──────────────────────────────────────────────────────────────────────┐   │
│  │                        NETWORK SECURITY                              │   │
│  │                                                                      │   │
│  │  NetworkPolicy: legal-ai-assistant-netpol                           │   │
│  │                                                                      │   │
│  │  INGRESS:                                                           │   │
│  │    From: ingress-nginx namespace → Port 8080                        │   │
│  │                                                                      │   │
│  │  EGRESS:                                                            │   │
│  │    To: postgres pods → Port 5432 (database)                         │   │
│  │    To: kube-system → Port 53/UDP (DNS)                              │   │
│  │    To: external → Port 443 (AI APIs: OpenAI, Claude, Gemini)        │   │
│  │                                                                      │   │
│  └──────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

## Environment Overlays

| Environment | Service Type | Database | Replicas | Resources |
|-------------|-------------|----------|----------|-----------|
| **Local** | NodePort (30080) | StatefulSet postgres | 1 (manual) | 1Gi/2000m CPU |
| **Staging** | LoadBalancer | Managed DB | 2-10 (HPA) | 1.5Gi/3000m CPU |
| **Production** | LoadBalancer | Managed DB | 2-10 (HPA) | 2Gi/4000m CPU |

## Data Flow

```
User Request → Ingress → Service → Pod (legal-ai-assistant)
                                          │
                                          ├──► PostgreSQL (queries)
                                          │
                                          └──► External APIs (HTTPS 443)
                                                  • OpenAI
                                                  • Anthropic Claude
                                                  • Google Gemini
```

## Deployment Order

1. **Namespace** - Creates isolated environment
2. **RBAC** - ServiceAccount, Role, RoleBinding
3. **ConfigMaps & Secrets** - Configuration must exist before pods
4. **PVC** - Storage for database (local only)
5. **PostgreSQL StatefulSet & Service** - Database ready
6. **Application Deployment & Service** - Main application
7. **HPA & PDB** - Autoscaling and disruption protection
8. **Ingress** - External access
9. **NetworkPolicy** - Security rules

## File Structure

```
k8s/
├── base/                    # Shared resources
│   ├── namespace.yaml
│   ├── app-deployment.yaml
│   ├── app-service.yaml
│   ├── app-configmap.yaml
│   ├── app-hpa.yaml
│   ├── app-pdb.yaml
│   ├── postgres-statefulset.yaml
│   ├── postgres-service.yaml
│   ├── postgres-pvc.yaml
│   ├── postgres-configmap.yaml
│   ├── ingress.yaml
│   ├── networkpolicy.yaml
│   └── rbac.yaml
│
├── overlays/
│   ├── local/               # minikube/kind
│   │   ├── app-configmap.yaml (patch)
│   │   ├── app-service.yaml (NodePort)
│   │   └── resources-patch.yaml
│   │
│   ├── staging/             # Cloud staging
│   │   ├── app-configmap.yaml (patch)
│   │   ├── ingress-patch.yaml
│   │   └── resources-patch.yaml
│   │
│   └── production/          # Cloud production
│       ├── app-configmap.yaml (patch)
│       ├── app-service.yaml (LoadBalancer)
│       ├── ingress-patch.yaml
│       ├── resources-patch.yaml
│       ├── replicas-patch.yaml
│       └── remove-postgres.yaml
│
└── scripts/
    ├── create-secrets.sh
    ├── deploy-local.sh
    ├── deploy-staging.sh
    ├── deploy-production.sh
    ├── health-check.sh
    ├── update-config.sh
    └── cleanup.sh
```
