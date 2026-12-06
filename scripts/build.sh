#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")/.."
npm --prefix frontend ci --no-audit --no-fund
npm --prefix frontend run build
mkdir -p backend/src/main/resources/static
cp -a frontend/dist/. backend/src/main/resources/static/
mvn -B -f backend/pom.xml verify
