#!/usr/bin/env bash
set -euo pipefail

ENVIRONMENT="${1:-}"
if [[ -z "$ENVIRONMENT" ]]; then
  echo "Usage: $0 <local|staging|production>" >&2
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OVERLAY_DIR="$SCRIPT_DIR/../overlays/$ENVIRONMENT"

if [[ ! -d "$OVERLAY_DIR" ]]; then
  echo "Overlay directory not found: $OVERLAY_DIR" >&2
  exit 1
fi

if [[ -z "${JWT_SECRET:-}" ]]; then
  echo "JWT_SECRET is required" >&2
  exit 1
fi

if [[ -z "${OPENAI_API_KEY:-}" ]]; then
  echo "OPENAI_API_KEY is required" >&2
  exit 1
fi

DB_PASSWORD="${SPRING_DATASOURCE_PASSWORD:-${POSTGRES_PASSWORD:-}}"
if [[ -z "$DB_PASSWORD" ]]; then
  echo "SPRING_DATASOURCE_PASSWORD or POSTGRES_PASSWORD is required" >&2
  exit 1
fi

cat > "$OVERLAY_DIR/app-secrets.yaml" <<EOF
apiVersion: v1
kind: Secret
metadata:
  name: app-secrets
  namespace: legal-ai
type: Opaque
stringData:
  JWT_SECRET: "$JWT_SECRET"
  SPRING_DATASOURCE_PASSWORD: "$DB_PASSWORD"
  OPENAI_API_KEY: "$OPENAI_API_KEY"
  ANTHROPIC_API_KEY: "${ANTHROPIC_API_KEY:-}"
  GOOGLE_AI_GEMINI_API_KEY: "${GOOGLE_AI_GEMINI_API_KEY:-}"
EOF

if [[ "$ENVIRONMENT" == "local" ]]; then
  if [[ -z "${POSTGRES_PASSWORD:-}" ]]; then
    echo "POSTGRES_PASSWORD is required for local postgres" >&2
    exit 1
  fi

  cat > "$OVERLAY_DIR/postgres-secrets.yaml" <<EOF
apiVersion: v1
kind: Secret
metadata:
  name: postgres-secrets
  namespace: legal-ai
type: Opaque
stringData:
  POSTGRES_PASSWORD: "$POSTGRES_PASSWORD"
EOF
fi

echo "Secrets written to $OVERLAY_DIR"
