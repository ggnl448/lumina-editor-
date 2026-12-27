#!/usr/bin/env bash
# Подготовка проекта Lumina: установка зависимостей и сборка TypeScript-сервиса ИИ.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
AI_DIR="$ROOT/ai-service"

if ! command -v node >/dev/null 2>&1; then
  echo "Ошибка: Node.js не найден в PATH. Установите Node.js 20+ и повторите запуск." >&2
  exit 1
fi

NODE_MAJOR="$(node -p "process.versions.node.split('.')[0]")"
if [ "$NODE_MAJOR" -lt 20 ]; then
  echo "Ошибка: требуется Node.js 20+, установлен $(node -v)." >&2
  exit 1
fi

if ! command -v npm >/dev/null 2>&1; then
  echo "Ошибка: npm не найден в PATH (обычно ставится вместе с Node.js)." >&2
  exit 1
fi

if ! command -v java >/dev/null 2>&1; then
  echo "Предупреждение: java не найдена в PATH. Для запуска приложения нужен JDK 17+." >&2
fi

echo "==> Установка зависимостей ai-service (npm install)"
cd "$AI_DIR"
npm install

echo "==> Сборка TypeScript (npm run build)"
npm run build

cd "$ROOT"
chmod +x gradlew 2>/dev/null || true
chmod +x scripts/*.sh 2>/dev/null || true

echo
echo "Готово! Запуск приложения:"
echo "  ./scripts/run.sh          (или ./gradlew :app:run)"
