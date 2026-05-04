#!/usr/bin/env bash
set -euo pipefail

# 백엔드 실행 (원격 DB/Redis + 로컬 n8n/Keycloak)
# 사용법: ./scripts/run-be.sh [--skip-infra]

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

SKIP_INFRA=false
for arg in "$@"; do
  case "$arg" in
    --skip-infra) SKIP_INFRA=true ;;
  esac
done

# .env 로드 (원격 Supabase/Upstash 크레덴셜)
if [ -f .env ]; then
  set -a
  source .env
  set +a
fi

# n8n/Keycloak 인프라 확인
if [ "$SKIP_INFRA" = false ]; then
  N8N_RUNNING=$(docker compose --profile local ps --format json 2>/dev/null | grep -c '"n8n"' || true)
  if [ "$N8N_RUNNING" -eq 0 ]; then
    echo "🐳 n8n/Keycloak 인프라 시작..."
    docker compose --profile local up -d
    echo ""
    echo "⏳ 인프라 준비 대기..."
    sleep 5
  fi
fi

echo "🚀 백엔드 시작 (Spring Boot)"
echo "   DB: ${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}"
echo "   Redis: ${REDIS_HOST}:${REDIS_PORT}"
echo "   포트: http://localhost:8080"
echo ""

cd backend
exec ./gradlew :app-api:bootRun \
  -Dspring.profiles.active=dev \
  --no-daemon
