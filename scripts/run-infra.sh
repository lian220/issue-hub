#!/usr/bin/env bash
set -euo pipefail

# 로컬 인프라 서비스 실행 (n8n + Keycloak)
# DB/Redis는 원격(Aiven/Upstash) 사용
# 사용법: ./scripts/run-infra.sh [up|down|ps|logs]

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

ACTION="${1:-up}"

case "$ACTION" in
  up)
    echo "🐳 로컬 인프라 시작 (n8n + Keycloak)..."
    docker compose --profile local up -d
    echo ""
    docker compose --profile local ps
    echo ""
    echo "📋 접속 정보:"
    echo "  n8n        : http://localhost:5678"
    echo "  Keycloak   : http://localhost:8180 (admin/issuehub_dev)"
    echo "  DB/Redis   : 원격 (Aiven/Upstash) — .env 참조"
    ;;
  down)
    echo "🛑 로컬 인프라 중지..."
    docker compose --profile local down
    ;;
  ps)
    docker compose --profile local ps
    ;;
  logs)
    SERVICE="${2:-}"
    if [ -n "$SERVICE" ]; then
      docker compose --profile local logs -f "$SERVICE"
    else
      docker compose --profile local logs -f
    fi
    ;;
  *)
    echo "사용법: $0 [up|down|ps|logs [service]]"
    exit 1
    ;;
esac
