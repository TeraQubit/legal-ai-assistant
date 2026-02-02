# Implementation Plan: Kubernetes Deployment

**Branch**: `004-kubernetes-deployment` | **Date**: 2026-02-02 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/004-kubernetes-deployment/spec.md`

## Summary

Deploy Legal AI Assistant to Kubernetes with support for local development (minikube/kind) and production cloud environments (AKS/EKS/GKE). Provide complete Kubernetes manifests for application and database deployment with ConfigMap/Secret-based configuration, health monitoring, auto-scaling, and zero-downtime rolling updates.

**Technical Approach**: Create layered Kubernetes manifest structure with base configurations and environment-specific overlays using Kustomize. Include Deployment, Service, ConfigMap, Secret, Ingress, HorizontalPodAutoscaler, and PersistentVolumeClaim resources. Provide deployment scripts for local and cloud environments.

## Technical Context

**Language/Version**: Kubernetes YAML manifests (API version apps/v1, v1, networking.k8s.io/v1)
**Primary Dependencies**:
- Existing Docker image from 003-enterprise-infrastructure (legal-ai-assistant:latest)
- PostgreSQL 16 container image (postgres:16 or pgvector/pgvector:pg16)
- Kubernetes 1.25+ cluster (local: minikube/kind, cloud: AKS/EKS/GKE)

**Storage**:
- PersistentVolumeClaims for PostgreSQL data persistence
- ConfigMaps for application configuration
- Secrets for sensitive credentials (database passwords, JWT secrets, API keys)

**Testing**:
- kubectl apply dry-run validation
- Manual deployment testing to local cluster (minikube)
- Health endpoint validation (curl /actuator/health)
- Load testing with auto-scaling verification

**Target Platform**: Kubernetes 1.25+ (any conformant distribution)

**Project Type**: Infrastructure deployment (Kubernetes manifests + deployment scripts)

**Performance Goals**:
- Sub-5-minute deployment from fresh clone (local)
- Sub-3-minute rolling updates
- Auto-scale 2-10 pods based on 70% CPU threshold within 2 minutes
- Support 100+ concurrent users with <500ms response time

**Constraints**:
- Zero-downtime deployments required
- Database must persist data across pod restarts
- Health probe failures must trigger automatic recovery within 30 seconds
- Rolling updates must maintain service availability

**Scale/Scope**:
- 2-10 application pod replicas (HPA controlled)
- 1 PostgreSQL StatefulSet replica (single instance, persistence via PVC)
- 3 environments: local (dev), staging, production
- ~15-20 Kubernetes manifest files across environments

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

**Status**: N/A - No project constitution defined yet

The project constitution file (`.specify/memory/constitution.md`) is empty. This feature focuses on infrastructure deployment rather than application code, so traditional code principles (library-first, TDD, etc.) don't directly apply. Infrastructure-as-code principles will be followed:

- Declarative manifests over imperative scripts
- Idempotent deployments
- Environment parity (dev/staging/prod use same base configs)
- Secrets never committed to version control
- Health checks and observability first-class citizens

## Project Structure

### Documentation (this feature)

```text
specs/004-kubernetes-deployment/
├── plan.md              # This file
├── research.md          # Kubernetes best practices, storage options, ingress controllers
├── data-model.md        # Kubernetes resource relationships and dependencies
├── quickstart.md        # Step-by-step deployment guide for local and cloud
├── contracts/           # N/A - no API contracts for infrastructure
└── tasks.md             # Implementation tasks (created by /speckit.tasks)
```

### Source Code (repository root)

```text
k8s/
├── base/                         # Kustomize base configurations
│   ├── kustomization.yaml
│   ├── namespace.yaml
│   ├── app-deployment.yaml       # Application deployment
│   ├── app-service.yaml          # Application service
│   ├── app-configmap.yaml        # Application config
│   ├── app-secrets.yaml.template # Secret template (not committed)
│   ├── app-hpa.yaml              # Horizontal Pod Autoscaler
│   ├── app-pdb.yaml              # Pod Disruption Budget
│   ├── postgres-statefulset.yaml # Database StatefulSet
│   ├── postgres-service.yaml     # Database service
│   ├── postgres-pvc.yaml         # Persistent volume claim
│   ├── postgres-configmap.yaml   # Database config
│   ├── ingress.yaml              # Ingress controller rules
│   ├── networkpolicy.yaml        # Network policies
│   └── rbac.yaml                 # Service accounts and roles
│
├── overlays/
│   ├── local/                    # Local dev (minikube/kind)
│   │   ├── kustomization.yaml
│   │   ├── app-service.yaml      # NodePort service
│   │   ├── app-configmap.yaml    # Dev-specific config
│   │   └── resources-patch.yaml  # Lower resource limits
│   │
│   ├── staging/                  # Staging environment
│   │   ├── kustomization.yaml
│   │   ├── app-configmap.yaml    # Staging config
│   │   ├── ingress-patch.yaml    # Staging domain
│   │   └── resources-patch.yaml  # Medium resource limits
│   │
│   └── production/               # Production environment
│       ├── kustomization.yaml
│       ├── app-configmap.yaml    # Production config
│       ├── ingress-patch.yaml    # Production domain + TLS
│       ├── resources-patch.yaml  # Full resource limits
│       └── replicas-patch.yaml   # Higher replica count
│
└── scripts/
    ├── deploy-local.sh           # Deploy to local cluster
    ├── deploy-staging.sh         # Deploy to staging
    ├── deploy-production.sh      # Deploy to production
    ├── create-secrets.sh         # Generate secrets from env vars
    ├── cleanup.sh                # Remove all resources
    └── health-check.sh           # Verify deployment health
```

**Structure Decision**: Kustomize-based structure chosen over Helm charts for simplicity. Base manifests contain common configuration shared across all environments. Overlays patch base configs for environment-specific variations (resource limits, ingress domains, replica counts). Scripts automate common deployment operations.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

N/A - No constitution violations. Infrastructure deployment is outside traditional code constitution scope.

## Phase 0: Research & Best Practices

**Research Topics**:

1. **Kubernetes Resource Configuration**
   - Best practices for resource requests/limits
   - HPA configuration for Java Spring Boot applications
   - PodDisruptionBudget settings for HA

2. **Storage Strategy**
   - StatefulSet vs external managed database (RDS/Cloud SQL)
   - PVC storage classes for different cloud providers
   - Backup and disaster recovery patterns

3. **Ingress Configuration**
   - Nginx Ingress Controller vs cloud provider ingress
   - TLS certificate management (cert-manager vs manual)
   - Path-based routing vs host-based routing

4. **Local Development**
   - Minikube vs kind vs Docker Desktop comparison
   - LoadBalancer service support in local clusters (MetalLB)
   - Local registry setup for development images

5. **Security Best Practices**
   - NetworkPolicy patterns for service isolation
   - RBAC minimal permissions
   - Secret management (sealed-secrets, external-secrets)

6. **Health Probes Configuration**
   - Liveness vs readiness vs startup probe tuning
   - Spring Boot Actuator health endpoint integration
   - Probe timing for slow-starting Java applications

## Phase 1: Design & Contracts

**Deliverables**:

1. **data-model.md**: Document Kubernetes resource types, their relationships, and configuration dependencies
2. **quickstart.md**: Step-by-step deployment guides for:
   - Local development (minikube setup → deploy → verify)
   - Staging deployment (cloud cluster → secrets → deploy)
   - Production deployment (with rollback procedures)
3. **contracts/**: N/A for infrastructure (no API contracts)

**Agent Context Update**: Add Kubernetes, Kustomize, kubectl to CLAUDE.md technology stack

## Phase 2: Task Generation

**Output**: `tasks.md` with ordered implementation tasks

Created by `/speckit.tasks` command (NOT part of this planning phase).

## Notes

- Existing Dockerfile from 003-enterprise-infrastructure will be used
- Database migrations handled by Flyway on application startup (init container pattern)
- Secrets management: Use kubectl create secret, never commit secrets to git
- Ingress assumes nginx-ingress controller pre-installed in cluster
- For production, consider migrating to external managed database (future enhancement)
