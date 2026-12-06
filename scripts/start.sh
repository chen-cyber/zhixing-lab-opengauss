#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")/.."
if [ ! -f .env ]; then echo 'Run python3 scripts/init_env.py first'; exit 1; fi
while IFS='=' read -r key value; do
  [[ "$key" =~ ^[A-Z_][A-Z0-9_]*$ ]] || continue
  export "$key=${value%$'\r'}"
done < .env
exec java -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai -jar backend/target/lab-reserve-1.0.0.jar
