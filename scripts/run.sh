#!/usr/bin/env bash
# Запуск Lumina: при необходимости собирает ai-service и запускает Compose-приложение.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if [ ! -f "$ROOT/ai-service/dist/server.js" ] || [ ! -d "$ROOT/ai-service/node_modules" ]; then
  echo "==> TypeScript-сервис ещё не подготовлен — запускаю setup.sh"
  "$ROOT/scripts/setup.sh"
fi

cd "$ROOT"
echo "==> Запуск Lumina (:app:run). Первая сборка Gradle может занять несколько минут."
exec ./gradlew :app:run
