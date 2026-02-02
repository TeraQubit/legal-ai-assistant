#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OVERLAY_DIR="$ROOT_DIR/k8s/overlays/local"

echo "=== Legal AI Assistant - Local Deployment ==="

# Check kubectl connectivity
echo "Checking Kubernetes cluster..."
if ! kubectl cluster-info &>/dev/null; then
  echo "ERROR: No Kubernetes cluster available."
  echo "Please start a local cluster (minikube, kind, or Docker Desktop Kubernetes)"
  exit 1
fi

# Check if secrets exist
if [[ ! -f "$OVERLAY_DIR/app-secrets.yaml" ]]; then
  echo "ERROR: Secrets not found. Run create-secrets.sh first:"
  echo "  ./k8s/scripts/create-secrets.sh local"
  exit 1
fi

# Check if Docker image exists
IMAGE="legal-ai-assistant:latest"
if ! docker image inspect "$IMAGE" &>/dev/null; then
  echo "WARNING: Docker image '$IMAGE' not found locally."
  echo "Building image..."
  "$ROOT_DIR/build-docker.sh"
fi

# Load image into kind if using kind cluster
if kind get clusters 2>/dev/null | grep -q .; then
  echo "Loading image into kind cluster..."
  kind load docker-image "$IMAGE" 2>/dev/null || true
fi

echo "Applying Kubernetes manifests..."
kubectl apply -k "$OVERLAY_DIR"

echo "Waiting for deployment to complete (timeout: 5 minutes)..."
kubectl rollout status deployment/legal-ai-assistant -n legal-ai --timeout=300s

echo ""
echo "=== Deployment Complete ==="
kubectl get pods -n legal-ai
echo ""
echo "Access the application at: http://localhost:30080"
echo "Health check: http://localhost:30080/actuator/health"
