#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
node scripts/init-local.mjs
docker compose --profile load up --build -d
printf '\nDashboard: http://localhost:5173\nCredentials: .local/access.txt\nHealth: http://localhost:8081/actuator/health\nFirst startup may take a minute; live telemetry needs two complete scrapes.\n'
