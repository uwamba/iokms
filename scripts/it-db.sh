#!/usr/bin/env bash
# Runs the backend build with its integration tests against a local PostgreSQL + pgvector,
# for machines where Docker (and so Testcontainers) is not available.
#
# Uses the private PostgreSQL in ~/.local/share/iokms-dev/pg17 (no sudo, no Docker),
# recreates the database iokms_it so every run starts clean, then runs `mvn verify`.
# If the private Redis in ~/.local/share/iokms-dev/redis exists, it is started and used too.
# Extra arguments go to Maven, for example: scripts/it-db.sh -Pquality
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PG_HOME="${HOME}/.local/share/iokms-dev/pg17"
BIN="${PG_HOME}/root/usr/lib/postgresql/17/bin"
PORT="${IOKMS_IT_DB_PORT:-5432}"
export PGPASSWORD="${IOKMS_IT_DB_PASSWORD:-iokms}"
USER_NAME="${IOKMS_IT_DB_USER:-iokms}"

if [[ ! -x "${BIN}/pg_ctl" ]]; then
  echo "No private PostgreSQL in ${PG_HOME}; see the README (development without Docker)." >&2
  exit 1
fi

if ! "${BIN}/pg_isready" -q -h 127.0.0.1 -p "${PORT}"; then
  "${BIN}/pg_ctl" -D "${PG_HOME}/data" -l "${PG_HOME}/postgres.log" \
    -o "-p ${PORT} -k ${PG_HOME}/run -c listen_addresses=127.0.0.1" -w start
fi

"${BIN}/psql" -q -h 127.0.0.1 -p "${PORT}" -U "${USER_NAME}" -d postgres \
  -c "DROP DATABASE IF EXISTS iokms_it WITH (FORCE)" -c "CREATE DATABASE iokms_it"

# The job queue's tests use the private Redis (see the README), database 15, emptied first
REDIS_HOME="${HOME}/.local/share/iokms-dev/redis"
REDIS_PORT="${IOKMS_IT_REDIS_PORT:-6379}"
if [[ -x "${REDIS_HOME}/redis-server" ]]; then
  if ! redis-cli -p "${REDIS_PORT}" ping >/dev/null 2>&1; then
    "${REDIS_HOME}/redis-server" --port "${REDIS_PORT}" --bind 127.0.0.1 --dir "${REDIS_HOME}" \
      --daemonize yes --logfile "${REDIS_HOME}/redis.log"
    sleep 1
  fi
  redis-cli -p "${REDIS_PORT}" -n 15 flushdb >/dev/null
  export IOKMS_IT_REDIS_PORT="${REDIS_PORT}"
  export IOKMS_IT_REDIS_DATABASE=15
fi

export IOKMS_IT_DB_URL="jdbc:postgresql://127.0.0.1:${PORT}/iokms_it"
export IOKMS_IT_DB_USER="${USER_NAME}"
export IOKMS_IT_DB_PASSWORD="${PGPASSWORD}"

cd "${ROOT}/backend"
exec mvn -B verify "$@"
