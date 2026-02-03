#!/usr/bin/env bash
set -euo pipefail

NAMESPACE="${1:-legal-ai}"
DEPLOYMENT="legal-ai-assistant"

echo "Restarting deployment $DEPLOYMENT in namespace $NAMESPACE to pick up ConfigMap changes..."
kubectl rollout restart deployment/$DEPLOYMENT -n "$NAMESPACE"
kubectl rollout status deployment/$DEPLOYMENT -n "$NAMESPACE" --timeout=300s
