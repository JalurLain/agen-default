#!/usr/bin/env bash
# Tunnel HTTPS publik sah untuk Agen Default Backend via Cloudflare Tunnel.
#
# Mode:
# 1. Quick tunnel (default, tanpa akun): URL acak https://<acak>.trycloudflare.com
#    diteruskan ke http://127.0.0.1:${PORT:-8787}. URL ditulis ke data/tunnel-url.txt.
#    URL BERUBAH setiap restart cloudflared — APK harus diisi ulang bila berubah.
# 2. Named tunnel (stabil, butuh akun Cloudflare + domain): bila env
#    CLOUDFLARE_TUNNEL_TOKEN terisi (dari dashboard Cloudflare Zero Trust >
#    Networks > Tunnels > buat tunnel > salin token), script menjalankan
#    tunnel bernama itu. Hostname publik diatur di dashboard (Public Hostname
#    -> http://127.0.0.1:8787); isi CLOUDFLARE_TUNNEL_HOSTNAME supaya URL-nya
#    ikut ditulis ke data/tunnel-url.txt. Lihat cloudflared-config.example.yml
#    untuk alternatif config file lokal (credentials file, tanpa token env).
#
# cloudflared resmi diunduh otomatis dari rilis GitHub cloudflare/cloudflared
# bila belum ada di PATH / bin/cloudflared. Override lokasi: CLOUDFLARED_BIN.
# Restart-safe: bila tunnel sudah jalan (pid hidup) script keluar tanpa
# menduplikasi; bila cloudflared mati, script me-restart dengan jeda 5 detik
# dan memperbarui data/tunnel-url.txt. Ctrl+C / SIGTERM menghentikan bersih.
set -euo pipefail
cd "$(dirname "$0")"

# Baca .env di samping script tanpa menimpa env asli (hanya key yang dipakai).
if [ -f .env ]; then
  while IFS='=' read -r key value; do
    case "$key" in
      PORT|CLOUDFLARE_TUNNEL_TOKEN|CLOUDFLARE_TUNNEL_HOSTNAME|DATA_DIR)
        value="${value%\"}"; value="${value#\"}"; value="${value%\'}"; value="${value#\'}"
        if [ -z "${!key:-}" ]; then export "$key=$value"; fi
        ;;
    esac
  done < <(grep -E '^(PORT|CLOUDFLARE_TUNNEL_TOKEN|CLOUDFLARE_TUNNEL_HOSTNAME|DATA_DIR)=' .env || true)
fi

PORT="${PORT:-8787}"
DATA_DIR="${DATA_DIR:-$PWD/data}"
mkdir -p "$DATA_DIR" bin
URL_FILE="$DATA_DIR/tunnel-url.txt"
PID_FILE="$DATA_DIR/cloudflared.pid"
LOG_FILE="$DATA_DIR/cloudflared.log"

# Sudah jalan? Jangan duplikasi.
if [ -f "$PID_FILE" ]; then
  old_pid="$(cat "$PID_FILE" 2>/dev/null || true)"
  if [ -n "$old_pid" ] && kill -0 "$old_pid" 2>/dev/null; then
    echo "[tunnel] Sudah jalan (pid $old_pid). URL: $(cat "$URL_FILE" 2>/dev/null || echo '(belum tercatat)')"
    exit 0
  fi
  rm -f "$PID_FILE"
fi

# Cari / unduh cloudflared resmi.
BIN="${CLOUDFLARED_BIN:-}"
if [ -n "$BIN" ] && [ ! -x "$BIN" ]; then DOWNLOAD_TO="$BIN"; BIN=""; fi
if [ -z "$BIN" ] && command -v cloudflared >/dev/null 2>&1; then BIN="$(command -v cloudflared)"; fi
if [ -z "$BIN" ] && [ -x "$PWD/bin/cloudflared" ]; then BIN="$PWD/bin/cloudflared"; fi
if [ -z "$BIN" ]; then
  case "$(uname -m)" in
    x86_64|amd64)   arch="amd64" ;;
    aarch64|arm64)  arch="arm64" ;;
    armv7l|armhf)   arch="arm" ;;
    *) echo "[tunnel] Arsitektur tidak dikenal: $(uname -m). Pasang cloudflared manual: https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/" >&2; exit 1 ;;
  esac
  url="https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-${arch}"
  echo "[tunnel] Mengunduh cloudflared resmi (${arch}) dari $url"
  tmp="${DOWNLOAD_TO:-$PWD/bin/cloudflared}.tmp.$$"
  mkdir -p "$(dirname "$tmp")"
  curl -fsSL --retry 3 -o "$tmp" "$url"
  chmod +x "$tmp"
  "$tmp" --version >/dev/null
  mv "$tmp" "${DOWNLOAD_TO:-$PWD/bin/cloudflared}"
  BIN="${DOWNLOAD_TO:-$PWD/bin/cloudflared}"
fi
echo "[tunnel] cloudflared: $BIN ($("$BIN" --version 2>/dev/null | head -n 1))"

CHILD_PID=""
cleanup() {
  if [ -n "$CHILD_PID" ] && kill -0 "$CHILD_PID" 2>/dev/null; then
    kill "$CHILD_PID" 2>/dev/null || true
    wait "$CHILD_PID" 2>/dev/null || true
  fi
  rm -f "$PID_FILE"
  exit 0
}
trap cleanup INT TERM

# Loop restart: tunnel harus tetap hidup walau cloudflared sesekali mati.
backoff=5
while true; do
  : > "$LOG_FILE"
  if [ -n "${CLOUDFLARE_TUNNEL_TOKEN:-}" ]; then
    echo "[tunnel] Mode named tunnel (token dari env, tidak dicetak)."
    if [ -n "${CLOUDFLARE_TUNNEL_HOSTNAME:-}" ]; then
      echo "https://${CLOUDFLARE_TUNNEL_HOSTNAME}" > "$URL_FILE"
      echo "[tunnel] URL publik: https://${CLOUDFLARE_TUNNEL_HOSTNAME} (ditulis ke $URL_FILE)"
    else
      echo "[tunnel] CLOUDFLARE_TUNNEL_HOSTNAME kosong: hostname publik sesuai pengaturan dashboard Cloudflare."
    fi
    "$BIN" tunnel --no-autoupdate run --token "$CLOUDFLARE_TUNNEL_TOKEN" >>"$LOG_FILE" 2>&1 &
  else
    echo "[tunnel] Mode quick tunnel -> http://127.0.0.1:${PORT}"
    # CLOUDFLARED_PROTOCOL=http2 bisa membantu di jaringan yang memblokir UDP/QUIC.
    if [ -n "${CLOUDFLARED_PROTOCOL:-}" ]; then
      "$BIN" tunnel --no-autoupdate --protocol "$CLOUDFLARED_PROTOCOL" --url "http://127.0.0.1:${PORT}" >>"$LOG_FILE" 2>&1 &
    else
      "$BIN" tunnel --no-autoupdate --url "http://127.0.0.1:${PORT}" >>"$LOG_FILE" 2>&1 &
    fi
  fi
  CHILD_PID=$!
  echo "$CHILD_PID" > "$PID_FILE"

  # Tangkap URL trycloudflare dari log (quick tunnel).
  if [ -z "${CLOUDFLARE_TUNNEL_TOKEN:-}" ]; then
    for _ in $(seq 1 60); do
      kill -0 "$CHILD_PID" 2>/dev/null || break
      found="$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$LOG_FILE" | head -n 1 || true)"
      if [ -n "$found" ]; then
        echo "$found" > "$URL_FILE"
        echo "[tunnel] URL publik HTTPS: $found"
        echo "[tunnel] Tersimpan di $URL_FILE — isi alamat ini di APK Agen Default."
        backoff=5
        break
      fi
      sleep 1
    done
  fi

  set +e
  wait "$CHILD_PID"
  code=$?
  set -e
  CHILD_PID=""
  rm -f "$PID_FILE"
  echo "[tunnel] cloudflared berhenti (exit $code). Log terakhir:" >&2
  tail -n 5 "$LOG_FILE" >&2 || true
  echo "[tunnel] Restart dalam ${backoff} detik (Ctrl+C untuk berhenti)..." >&2
  sleep "$backoff"
  backoff=$(( backoff * 2 )); [ "$backoff" -gt 60 ] && backoff=60
done
