#!/usr/bin/env bash
set -euo pipefail

NAMESPACE="legal-ai"
SERVICE_NAME="legal-ai-assistant"
MAX_RETRIES="${1:-1}"
RETRY_INTERVAL=5

echo "=== Legal AI Assistant - Health Check ==="

# Check if service exists
if ! kubectl get svc -n "$NAMESPACE" "$SERVICE_NAME" &>/dev/null; then
  echo "ERROR: Service $SERVICE_NAME not found in namespace $NAMESPACE"
  echo "Has the application been deployed? Run: ./k8s/scripts/deploy-local.sh"
  exit 1
fi

# Get NodePort
NODE_PORT=$(kubectl get svc -n "$NAMESPACE" "$SERVICE_NAME" -o jsonpath='{.spec.ports[0].nodePort}' 2>/dev/null)

if [[ -z "$NODE_PORT" ]]; then
  # Try LoadBalancer external IP
  EXTERNAL_IP=$(kubectl get svc -n "$NAMESPACE" "$SERVICE_NAME" -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null)
  if [[ -n "$EXTERNAL_IP" ]]; then
    HEALTH_URL="http://${EXTERNAL_IP}/actuator/health"
  else
    echo "ERROR: Could not determine service endpoint (no NodePort or LoadBalancer IP)"
    exit 1
  fi
else
  HEALTH_URL="http://localhost:${NODE_PORT}/actuator/health"
fi

echo "Health URL: $HEALTH_URL"
echo ""

# Pod status
echo "Pod Status:"
kubectl get pods -n "$NAMESPACE" -l app=legal-ai-assistant --no-headers
echo ""

# Health check with retry
for i in $(seq 1 "$MAX_RETRIES"); do
  echo "Health check attempt $i/$MAX_RETRIES..."

  if curl -fsS --connect-timeout 5 "$HEALTH_URL" 2>/dev/null; then
    echo ""
    echo ""
    echo "=== Health Check PASSED ==="
    exit 0
  fi

  if [[ $i -lt $MAX_RETRIES ]]; then
    echo "Waiting ${RETRY_INTERVAL}s before retry..."
    sleep $RETRY_INTERVAL
  fi
done

echo ""
echo "=== Health Check FAILED ==="
echo "Application may still be starting. Check logs with:"
echo "  kubectl logs -f deployment/legal-ai-assistant -n legal-ai"
exit 1
