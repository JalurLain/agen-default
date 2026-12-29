#!/usr/bin/env bash
# Watchdog Agen Default Backend 6.0: backend + tunnel tetap hidup.
# Restart backend bila mati / /health gagal 3x berturut; tunnel diurus
# start-tunnel.sh (restart sendiri). Ctrl+C / SIGTERM berhenti bersih.
set -uo pipefail
cd "$(dirname "$0")"
PORT="${PORT:-8787}"
mkdir -p data
BACKEND_PID=""
TUNNEL_PID=""
cleanup() {
  [ -n "$BACKEND_PID" ] && kill "$BACKEND_PID" 2>/dev/null || true
  [ -n "$TUNNEL_PID" ] && kill "$TUNNEL_PID" 2>/dev/null || true
  exit 0
}
trap cleanup INT TERM

start_backend() {
  node server.mjs >>data/backend.log 2>&1 &
  BACKEND_PID=$!
  echo "[run] backend pid $BACKEND_PID"
}
start_backend
if [ "${WITH_TUNNEL:-1}" = "1" ]; then
  bash start-tunnel.sh >>data/tunnel-run.log 2>&1 &
  TUNNEL_PID=$!
  echo "[run] tunnel pid $TUNNEL_PID"
fi

fails=0
while true; do
  sleep 15
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    echo "[run] backend mati, restart..."
    start_backend; fails=0; continue
  fi
  if curl -fsS --max-time 5 "http://127.0.0.1:${PORT}/health" >/dev/null 2>&1; then
    fails=0
  else
    fails=$((fails + 1))
    echo "[run] health gagal ($fails/3)"
    if [ "$fails" -ge 3 ]; then
      echo "[run] restart backend..."
      kill "$BACKEND_PID" 2>/dev/null || true
      sleep 2
      start_backend; fails=0
    fi
  fi
done
