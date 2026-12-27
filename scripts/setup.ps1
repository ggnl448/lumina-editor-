# Подготовка проекта Lumina: установка зависимостей и сборка TypeScript-сервиса ИИ.
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$AiDir = Join-Path $Root "ai-service"

if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    Write-Error "Node.js не найден в PATH. Установите Node.js 20+ и повторите запуск."
    exit 1
}

$NodeMajor = [int](node -p "process.versions.node.split('.')[0]")
if ($NodeMajor -lt 20) {
    Write-Error "Требуется Node.js 20+, установлен $(node -v)."
    exit 1
}

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
    Write-Error "npm не найден в PATH (обычно ставится вместе с Node.js)."
    exit 1
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Warning "java не найдена в PATH. Для запуска приложения нужен JDK 17+."
}

Write-Host "==> Установка зависимостей ai-service (npm install)"
Set-Location $AiDir
npm install
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "==> Сборка TypeScript (npm run build)"
npm run build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Set-Location $Root

Write-Host ""
Write-Host "Готово! Запуск приложения:"
Write-Host "  .\scripts\run.ps1          (или .\gradlew.bat :app:run)"
