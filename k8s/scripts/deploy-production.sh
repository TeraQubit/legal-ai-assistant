#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OVERLAY_DIR="$ROOT_DIR/k8s/overlays/production"
NAMESPACE="legal-ai"
DEPLOYMENT="legal-ai-assistant"

if [[ "${1:-}" == "--rollback" ]]; then
  echo "Rolling back deployment $DEPLOYMENT in namespace $NAMESPACE..."
  kubectl rollout undo deployment/$DEPLOYMENT -n "$NAMESPACE"
  kubectl rollout status deployment/$DEPLOYMENT -n "$NAMESPACE" --timeout=300s
  exit 0
fi

if [[ ! -f "$OVERLAY_DIR/app-secrets.yaml" ]]; then
  echo "Missing $OVERLAY_DIR/app-secrets.yaml. Run create-secrets.sh production first." >&2
  exit 1
fi

echo "Validating kubectl context..."
kubectl cluster-info > /dev/null

kubectl apply -k "$OVERLAY_DIR"

kubectl rollout status deployment/$DEPLOYMENT -n "$NAMESPACE" --timeout=300s
kubectl get pods -n "$NAMESPACE"

echo "Deployment complete. Use '$0 --rollback' to rollback if needed."
