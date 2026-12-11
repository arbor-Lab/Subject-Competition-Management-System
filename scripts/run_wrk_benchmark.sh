#!/usr/bin/env bash
# SCMS 压测脚本：wrk --latency，真实 JWT，校验 HTTP 200
set -euo pipefail

BASE_URL="${BASE_URL:-http://127.0.0.1:8081}"
LOGIN_PATH="${LOGIN_PATH:-/api/auth/signin}"
USER_UID="${SCMS_UID:-2024013001}"
PASSWORD="${SCMS_PASS:-123456}"
DURATION="${DURATION:-15s}"
CONCURRENCY_LIST="${CONCURRENCY_LIST:-50 100 200}"
MODE_LABEL="${1:-unknown}"
TARGETS="${TARGETS:-/api/competitions?page=0&size=20 /api/recommendations/teammates/1}"

command -v wrk >/dev/null 2>&1 || { echo "ERROR: wrk not installed" >&2; exit 1; }

TOKEN=$(curl -fsS -X POST "${BASE_URL}${LOGIN_PATH}" \
  -H "Content-Type: application/json" \
  -d "{\"uid\":\"${USER_UID}\",\"password\":\"${PASSWORD}\"}" \
  | python3 -c "import sys,json;print(json.load(sys.stdin).get('token',''))")
[ -n "${TOKEN}" ] || { echo "ERROR: login failed" >&2; exit 1; }

for TARGET_PATH in ${TARGETS}; do
  CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${TOKEN}" "${BASE_URL}${TARGET_PATH}")
  echo "=== [${MODE_LABEL}] sanity ${TARGET_PATH} -> HTTP ${CODE} ==="
  [ "${CODE}" = "200" ] || { echo "ERROR: expected 200" >&2; exit 1; }

  wrk -t4 -c20 -d3s -H "Authorization: Bearer ${TOKEN}" "${BASE_URL}${TARGET_PATH}" >/dev/null

  for C in ${CONCURRENCY_LIST}; do
    echo ""
    echo "--- [${MODE_LABEL}] target=${TARGET_PATH} c=${C} d=${DURATION} ---"
    wrk -t4 -c"${C}" -d"${DURATION}" --latency \
      -H "Authorization: Bearer ${TOKEN}" \
      "${BASE_URL}${TARGET_PATH}"
  done
done
