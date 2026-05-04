#!/usr/bin/env bash
set -euo pipefail

# 전체 실행 (n8n/Keycloak + 백엔드 + 프론트엔드)
# DB/Redis는 원격 (Aiven/Upstash)
# 사용법: ./scripts/run-all.sh
# 종료: Ctrl+C

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

cleanup() {
  echo ""
  echo "🛑 모든 서비스 종료..."
  kill $BE_PID $FE_PID 2>/dev/null || true
  wait $BE_PID $FE_PID 2>/dev/null || true
  echo "✅ 종료 완료 (n8n/Keycloak은 유지. 중지: ./scripts/run-infra.sh down)"
}
trap cleanup EXIT

# 1. 인프라 (n8n + Keycloak)
echo "=== 1/3 인프라 ==="
./scripts/run-infra.sh up
sleep 5

# 2. 백엔드 (백그라운드)
echo ""
echo "=== 2/3 백엔드 ==="
./scripts/run-be.sh --skip-infra &
BE_PID=$!
sleep 15

# 3. 프론트엔드 (백그라운드)
echo ""
echo "=== 3/3 프론트엔드 ==="
./scripts/run-fe.sh &
FE_PID=$!

echo ""
echo "============================================"
echo "  IssueHub 전체 서비스 실행 중"
echo "============================================"
echo "  Frontend : http://localhost:3000"
echo "  Backend  : http://localhost:8080"
echo "  n8n      : http://localhost:5678"
echo "  Keycloak : http://localhost:8180"
echo "  DB       : Aiven (원격)"
echo "  Redis    : Upstash (원격)"
echo "============================================"
echo "  종료: Ctrl+C"
echo "============================================"

wait
