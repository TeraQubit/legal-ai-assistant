# Tasks: Kubernetes Deployment

**Input**: Design documents from `/specs/004-kubernetes-deployment/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, quickstart.md

**Tests**: Manual deployment testing and health check validation (no unit tests for infrastructure)

**Organization**: Tasks grouped by user story to enable independent implementation and testing.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3, US4, US5)
- Exact file paths included in descriptions

## Path Conventions

This is a Kubernetes infrastructure project:
- Manifests: `k8s/base/`, `k8s/overlays/`
- Scripts: `k8s/scripts/`
- Documentation: `specs/004-kubernetes-deployment/`

---

## Phase 1: Setup (Directory Structure)

**Purpose**: Create Kustomize-based directory structure for Kubernetes manifests

- [X] T001 Create k8s directory structure (base/, overlays/{local,staging,production}, scripts/)
- [X] T002 [P] Create base/kustomization.yaml with resource list
- [X] T003 [P] Create overlays/local/kustomization.yaml referencing base
- [X] T004 [P] Create overlays/staging/kustomization.yaml referencing base
- [X] T005 [P] Create overlays/production/kustomization.yaml referencing base

---

## Phase 2: Foundational (Namespace & Secrets)

**Purpose**: Core infrastructure required by all user stories

**⚠️ CRITICAL**: User story implementation cannot begin until these tasks are complete

- [X] T006 Create base/namespace.yaml with legal-ai namespace
- [X] T007 [P] Create base/app-secrets.yaml.template (NEVER commit actual secrets)
- [X] T008 [P] Create base/postgres-secrets.yaml.template (NEVER commit actual secrets)
- [X] T009 Create scripts/create-secrets.sh to generate secrets from environment variables
- [X] T010 [P] Add .gitignore entries for k8s/**/*-secrets.yaml (exclude templates)

**Checkpoint**: Foundation ready - user story implementation can begin

---

## Phase 3: User Story 1 - Local Development Deployment (Priority: P1) 🎯 MVP

**Goal**: Deploy application to local Kubernetes cluster (minikube/kind) with StatefulSet PostgreSQL

**Independent Test**: Run `kubectl apply -k k8s/overlays/local` and verify `curl http://localhost:30080/actuator/health` returns UP

### Implementation for User Story 1

- [X] T011 [P] [US1] Create base/app-deployment.yaml with application Deployment resource
- [X] T012 [P] [US1] Create base/app-service.yaml with ClusterIP Service
- [X] T013 [P] [US1] Create base/app-configmap.yaml with non-sensitive application config
- [X] T014 [P] [US1] Create base/postgres-statefulset.yaml with PostgreSQL StatefulSet
- [X] T015 [P] [US1] Create base/postgres-service.yaml with headless Service
- [X] T016 [P] [US1] Create base/postgres-pvc.yaml with PersistentVolumeClaim template
- [X] T017 [P] [US1] Create base/postgres-configmap.yaml with PostgreSQL initialization config
- [X] T018 [US1] Update base/app-deployment.yaml with resource requests (1Gi mem, 500m CPU) and limits (1Gi mem, 2000m CPU)
- [X] T019 [US1] Add startup probe to base/app-deployment.yaml (180s timeout via 36 failures × 5s)
- [X] T020 [US1] Add liveness probe to base/app-deployment.yaml (90s delay, 10s interval)
- [X] T021 [US1] Add readiness probe to base/app-deployment.yaml (30s delay, 5s interval)
- [X] T022 [US1] Configure app-deployment.yaml to mount app-config ConfigMap as environment variables
- [X] T023 [US1] Configure app-deployment.yaml to mount app-secrets Secret as environment variables
- [X] T024 [US1] Create overlays/local/app-service.yaml patch to change Service type to NodePort (port 30080)
- [X] T025 [US1] Create overlays/local/app-configmap.yaml with local-specific config (database URL, profile)
- [X] T026 [US1] Create overlays/local/resources-patch.yaml with lower resource limits for dev
- [X] T027 [US1] Update overlays/local/kustomization.yaml to include all base resources and patches
- [X] T028 [US1] Create scripts/deploy-local.sh to automate local cluster deployment
- [X] T029 [US1] Create scripts/health-check.sh to verify deployment health
- [X] T030 [US1] Create scripts/cleanup.sh to remove all Kubernetes resources
- [ ] T031 [US1] Test local deployment end-to-end using deploy-local.sh and health-check.sh *(requires K8s cluster)*

**Checkpoint**: Local deployment working. Can deploy to minikube/kind and access via NodePort.

---

## Phase 4: User Story 2 - Production Cloud Deployment (Priority: P2)

**Goal**: Deploy application to cloud Kubernetes (AKS/EKS/GKE) with managed database

**Independent Test**: Deploy to cloud cluster and verify application accessible via LoadBalancer with HTTPS

### Implementation for User Story 2

- [X] T032 [P] [US2] Create base/app-hpa.yaml with HorizontalPodAutoscaler (minReplicas: 2, maxReplicas: 10, CPU: 70%, Mem: 80%)
- [X] T033 [P] [US2] Create base/app-pdb.yaml with PodDisruptionBudget (minAvailable: 1)
- [X] T034 [P] [US2] Create base/ingress.yaml with Nginx Ingress rules and TLS configuration
- [X] T035 [P] [US2] Create base/networkpolicy.yaml with app-to-db and ingress-to-app policies
- [X] T036 [P] [US2] Create base/rbac.yaml with ServiceAccount, Role, and RoleBinding
- [X] T037 [US2] Update base/app-deployment.yaml with production resource requests (2Gi mem, 1000m CPU) and limits (2Gi mem, 4000m CPU)
- [X] T038 [US2] Add HPA scale-up/scale-down behavior to base/app-hpa.yaml (aggressive up, conservative down)
- [X] T039 [US2] Create overlays/production/app-configmap.yaml with production database connection (managed RDS/Azure/GCP)
- [X] T040 [US2] Create overlays/production/app-service.yaml patch to change Service type to LoadBalancer
- [X] T041 [US2] Create overlays/production/ingress-patch.yaml with production domain and cert-manager annotations
- [X] T042 [US2] Create overlays/production/resources-patch.yaml with full production resource allocations
- [X] T043 [US2] Create overlays/production/replicas-patch.yaml to set deployment replicas to 2 (HPA will manage)
- [X] T044 [US2] Remove postgres StatefulSet from production kustomization (use managed database)
- [X] T045 [US2] Create scripts/deploy-production.sh with pre-deployment validation checks
- [X] T046 [US2] Add rollback procedure to scripts/deploy-production.sh
- [X] T047 [US2] Update quickstart.md with production deployment guide including DNS setup
- [ ] T048 [US2] Test production deployment to cloud cluster with managed database *(requires cloud K8s)*

**Checkpoint**: Production deployment operational. Zero-downtime rolling updates working with HPA auto-scaling.

---

## Phase 5: User Story 3 - Staging Environment Deployment (Priority: P3)

**Goal**: Deploy to staging namespace with production-like configuration but lower resources

**Independent Test**: Deploy to staging namespace and verify integration tests pass

### Implementation for User Story 3

- [X] T049 [P] [US3] Create overlays/staging/app-configmap.yaml with staging database connection
- [X] T050 [P] [US3] Create overlays/staging/ingress-patch.yaml with staging domain (staging.legal-ai.example.com)
- [X] T051 [P] [US3] Create overlays/staging/resources-patch.yaml with medium resource allocations (1.5Gi mem, 750m-3000m CPU)
- [X] T052 [US3] Update overlays/staging/kustomization.yaml with staging-specific patches
- [X] T053 [US3] Create scripts/deploy-staging.sh with staging environment validation
- [X] T054 [US3] Add staging deployment guide to quickstart.md
- [ ] T055 [US3] Test staging deployment and verify environment isolation from production *(requires K8s cluster)*

**Checkpoint**: Staging environment operational. Can test new features in production-like setup before release.

---

## Phase 6: User Story 4 - Configuration Management (Priority: P2)

**Goal**: Externalize all configuration via ConfigMaps and Secrets with hot-reload capability

**Independent Test**: Update ConfigMap and verify rolling restart applies changes without image rebuild

### Implementation for User Story 4

- [X] T056 [US4] Document all environment variables in base/app-configmap.yaml with comments
- [X] T057 [US4] Create separate ConfigMaps for each environment with environment-specific values
- [X] T058 [US4] Add validation to scripts/create-secrets.sh to ensure required secrets are set
- [X] T059 [US4] Create scripts/update-config.sh to trigger rolling restart after ConfigMap changes
- [X] T060 [US4] Add ConfigMap update procedure to quickstart.md with kubectl edit examples
- [ ] T061 [US4] Test ConfigMap hot-reload by changing log level and verifying rolling restart *(requires K8s cluster)*

**Checkpoint**: Configuration management complete. Can update config without rebuilding containers.

---

## Phase 7: User Story 5 - Health Monitoring and Observability (Priority: P2)

**Goal**: Configure health probes and validate auto-recovery on failures

**Independent Test**: Kill pod or make health endpoint fail, verify Kubernetes auto-recovers within 30s

### Implementation for User Story 5

- [X] T062 [US5] Verify Spring Boot Actuator health endpoints are enabled in application.properties
- [X] T063 [US5] Add startup probe configuration with 180s timeout to handle slow Java startup
- [X] T064 [US5] Add liveness probe with /actuator/health/liveness endpoint (90s delay, 10s interval, 3 failures)
- [X] T065 [US5] Add readiness probe with /actuator/health/readiness endpoint (30s delay, 5s interval, 3 failures)
- [ ] T066 [US5] Test liveness probe by killing application process inside pod and verifying restart *(requires K8s cluster)*
- [ ] T067 [US5] Test readiness probe by making database unavailable and verifying pod removed from service endpoints *(requires K8s cluster)*
- [ ] T068 [US5] Test startup probe by deploying and ensuring pod not killed during 3-minute initialization *(requires K8s cluster)*
- [X] T069 [US5] Document health probe behavior and troubleshooting in quickstart.md

**Checkpoint**: Health monitoring operational. Automated recovery working for pod failures and unhealthy states.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Final validation, documentation, and deployment readiness

- [X] T070 [P] Validate all manifests with kubectl apply --dry-run=client
- [ ] T071 [P] Test deployment scripts on fresh cluster to verify idempotency *(requires K8s cluster)*
- [ ] T072 Validate quickstart.md scenarios work end-to-end (local, staging, production) *(requires K8s cluster)*
- [X] T073 [P] Add resource limits to all containers to prevent unbounded consumption
- [X] T074 Create deployment architecture diagram showing resource relationships
- [X] T075 [P] Document rollback procedures for failed deployments in quickstart.md
- [X] T076 Add troubleshooting section to quickstart.md with common issues and solutions
- [X] T077 [P] Create README.md in k8s/ directory with overview and quick commands
- [ ] T078 Validate NetworkPolicy rules allow required traffic and block unauthorized access *(requires K8s cluster)*
- [X] T079 [P] Security review: verify Secrets never committed, RBAC follows least privilege
- [ ] T080 Final deployment test: Deploy to all three environments and verify health *(requires K8s cluster)*

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Setup) ──────────────────────────────────────────┐
                                                           │
Phase 2 (Foundational) ───────────────────────────────────┤
         │                                                 │
         ├──► Phase 3 (US1: Local Dev) ──┬──► Phase 8     │
         │                                │                │
         ├──► Phase 4 (US2: Production) ─┤                │
         │                                │                │
         ├──► Phase 5 (US3: Staging) ────┤                │
         │                                │                │
         ├──► Phase 6 (US4: Config Mgmt)─┤                │
         │                                │                │
         └──► Phase 7 (US5: Health) ─────┘                │
                                                           │
                          All phases complete ◄────────────┘
```

### User Story Dependencies

| User Story | Depends On | Can Parallel With |
|------------|------------|-------------------|
| US1 (Local Dev) | Foundational | US2, US3, US4, US5 |
| US2 (Production) | Foundational | US1, US3, US4, US5 |
| US3 (Staging) | Foundational | US1, US2, US4, US5 |
| US4 (Config Mgmt) | Foundational | US1, US2, US3, US5 |
| US5 (Health) | Foundational | US1, US2, US3, US4 |

### Within Each User Story

1. Base manifests before overlays
2. ConfigMaps and Secrets before Deployments
3. Services before Ingress
4. Core resources before patches
5. Deployment scripts after manifests
6. Testing after deployment

### Parallel Opportunities

**Phase 1 (Setup)**:
- T002, T003, T004, T005 can run in parallel (different files)

**Phase 2 (Foundational)**:
- T007, T008, T010 can run in parallel

**Phase 3 (US1)**:
- T011-T017 can run in parallel (base manifests, different files)
- T024, T025, T026 can run in parallel (overlay patches, different files)

**Phase 4 (US2)**:
- T032-T036 can run in parallel (new base resources)
- T039, T040, T041, T042, T043 can run in parallel (production patches)

**Phase 5 (US3)**:
- T049, T050, T051 can run in parallel (staging patches, different files)

**Phase 8 (Polish)**:
- T070, T071, T073, T075, T077, T079 can run in parallel

---

## Parallel Example: User Story 1 (Local Development)

```bash
# Launch all base manifests in parallel (T011-T017):
Task: "Create base/app-deployment.yaml with application Deployment resource"
Task: "Create base/app-service.yaml with ClusterIP Service"
Task: "Create base/app-configmap.yaml with non-sensitive application config"
Task: "Create base/postgres-statefulset.yaml with PostgreSQL StatefulSet"
Task: "Create base/postgres-service.yaml with headless Service"
Task: "Create base/postgres-pvc.yaml with PersistentVolumeClaim template"
Task: "Create base/postgres-configmap.yaml with PostgreSQL initialization config"

# Launch all local overlay patches in parallel (T024-T026):
Task: "Create overlays/local/app-service.yaml patch to change Service type to NodePort"
Task: "Create overlays/local/app-configmap.yaml with local-specific config"
Task: "Create overlays/local/resources-patch.yaml with lower resource limits"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001-T005) → Directory structure ready
2. Complete Phase 2: Foundational (T006-T010) → Secrets management ready
3. Complete Phase 3: User Story 1 (T011-T031) → Local deployment working
4. **STOP and VALIDATE**: Test local deployment with `kubectl apply -k k8s/overlays/local`
5. If working, developers can use local K8s environment

### Recommended Delivery Order

1. **Local Development First**: US1 (P1) - Enables developer testing
2. **Production Ready**: US2 (P2) - Cloud deployment with auto-scaling
3. **Testing Environment**: US3 (P3) - Staging for QA
4. **Operational Excellence**: US4 (P2) + US5 (P2) - Config management and health monitoring

### Full Deployment Completion

```
Week 1: Phase 1-2 (Setup + Foundational) → Base structure ready
Week 1: Phase 3 (US1) → Local development deployment working
Week 2: Phase 4 (US2) → Production deployment with HPA and ingress
Week 2: Phase 5-7 (US3, US4, US5) → Staging, config, health monitoring
Week 3: Phase 8 (Polish) → Documentation, validation, security review
```

---

## Summary

| Phase | User Story | Tasks | Parallel Tasks |
|-------|------------|-------|----------------|
| 1 | Setup | 5 | 4 |
| 2 | Foundational | 5 | 3 |
| 3 | US1: Local Dev (P1) | 21 | 10 |
| 4 | US2: Production (P2) | 17 | 6 |
| 5 | US3: Staging (P3) | 7 | 3 |
| 6 | US4: Config (P2) | 6 | 0 |
| 7 | US5: Health (P2) | 8 | 0 |
| 8 | Polish | 11 | 6 |
| **Total** | | **80** | **32** |

---

## Notes

- [P] tasks can run in parallel (different files, no dependencies)
- [Story] label maps task to specific user story
- Each user story is independently deployable and testable
- No unit tests (infrastructure manifests tested via deployment validation)
- Commit after completing each manifest or logical group
- Secrets NEVER committed to git (use .template files)
- Stop at any checkpoint to validate independently
- Production requires managed database (don't use StatefulSet in production)
- Use kubectl apply --dry-run=client to validate syntax before applying
