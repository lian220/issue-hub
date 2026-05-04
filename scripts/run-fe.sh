#!/usr/bin/env bash
set -euo pipefail

# 프론트엔드 실행 (Next.js dev server)
# 사용법: ./scripts/run-fe.sh

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR/frontend"

# node_modules 확인
if [ ! -d "node_modules" ]; then
  echo "📦 의존성 설치 중..."
  npm install
fi

echo "🌐 프론트엔드 시작 (Next.js + Turbopack)..."
echo "   URL: http://localhost:3000"
echo ""

exec npm run dev
