#!/usr/bin/env bash
set -Eeo pipefail
: "${DB_PASSWORD:?Set DB_PASSWORD}"
: "${DB_SUPER_PASSWORD:?Set DB_SUPER_PASSWORD}"
# openGauss requires the initial administrator password to be changed first.
gsql -d postgres -v ON_ERROR_STOP=1 -v root_password="$DB_SUPER_PASSWORD" <<'SQL'
ALTER USER opengauss PASSWORD :'root_password';
SQL
# Use gsql's quoted variables; never interpolate a password into SQL text.
gsql -d postgres -v ON_ERROR_STOP=1 -v app_password="$DB_PASSWORD" <<'SQL'
CREATE USER lab_app WITH PASSWORD :'app_password';
CREATE DATABASE lab_reserve WITH OWNER lab_app DBCOMPATIBILITY='PG';
SQL
gsql -d lab_reserve -v ON_ERROR_STOP=1 <<'SQL'
GRANT USAGE,CREATE ON SCHEMA public TO lab_app;
SQL
# Small teaching deployments need modest memory. No database port is published.
gs_guc set -D "$PGDATA" -c "shared_buffers=128MB" -c "max_process_memory=2GB" -c "max_connections=60"
