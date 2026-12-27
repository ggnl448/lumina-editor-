# Запуск Lumina: при необходимости собирает ai-service и запускает Compose-приложение.
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$Dist = Join-Path $Root "ai-service\dist\server.js"
$Modules = Join-Path $Root "ai-service\node_modules"

if ((-not (Test-Path $Dist)) -or (-not (Test-Path $Modules))) {
    Write-Host "==> TypeScript-сервис ещё не подготовлен — запускаю setup.ps1"
    & (Join-Path $PSScriptRoot "setup.ps1")
}

Set-Location $Root
Write-Host "==> Запуск Lumina (:app:run). Первая сборка Gradle может занять несколько минут."
& (Join-Path $Root "gradlew.bat") ":app:run"
exit $LASTEXITCODE
