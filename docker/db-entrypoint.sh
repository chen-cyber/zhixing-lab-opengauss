#!/usr/bin/env bash
set -Eeo pipefail
source /var/lib/opengauss/entrypoint.sh
docker_init_database_dir() {
  gs_initdb -D "$PGDATA" --nodename="${GS_NODENAME:-labdb}" --encoding=UTF8 --locale=C --pwfile=<(printf '%s\n' "$GS_PASSWORD")
}
# The upstream SQL helper echoes passwords. Override it before initialization.
docker_process_sql() {
  local runner=(gsql -v ON_ERROR_STOP=1 --username "$GS_USER" --password "$GS_PASSWORD")
  if [ -n "${GS_DB:-}" ]; then runner+=(--dbname "$GS_DB"); fi
  PGHOST='' PGHOSTADDR='' "${runner[@]}" "$@"
}
# Only the two application containers and local health checks may connect.
opengauss_setup_hba_conf() {
  printf '\nhost lab_reserve lab_app %s sha256\n' "${LAB_APP_CIDR:-172.30.90.10/32}" >> "$PGDATA/pg_hba.conf"
  printf 'host lab_reserve lab_app %s sha256\n' "${LAB_JSP_CIDR:-172.30.90.12/32}" >> "$PGDATA/pg_hba.conf"
}
opengauss_setup_postgresql_conf() {
  printf "\nlisten_addresses='*'\nport=%s\nshared_buffers=128MB\nmax_process_memory=2GB\nmax_connections=60\n" "${GS_PORT:-5432}" >> "$PGDATA/postgresql.conf"
}
if [ "$(id -u)" = 0 ]; then
  docker_setup_env
  docker_create_db_directories
  mkdir -p /var/lib/opengauss/log
  chown opengauss /var/lib/opengauss/log
  exec gosu opengauss bash "$0" "$@"
fi
_main "$@"
