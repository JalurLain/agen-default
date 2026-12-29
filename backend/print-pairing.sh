#!/usr/bin/env bash
# Cetak pairing sekali isi untuk APK: link agen-default://pair?url=..&token=..
# pengguna ketuk link / tempel string ini sekali di Pengaturan APK.
# JANGAN bagikan ke orang lain: token = kunci penuh backend.
set -euo pipefail
cd "$(dirname "$0")"
DATA_DIR="${DATA_DIR:-$PWD/data}"
URL="$(cat "$DATA_DIR/tunnel-url.txt" 2>/dev/null || true)"
# 7.0: URL stabil (Worker proxy) menang atas URL tunnel yang berubah-ubah.
if [ -f .env ]; then
  STABLE="$(grep -E '^STABLE_URL=' .env | tail -n 1 | cut -d= -f2- | tr -d '"' || true)"
  [ -n "$STABLE" ] && URL="$STABLE"
fi
# Token efektif sama seperti server.mjs: PAIRING_TOKEN di .env menang atas data/token.txt.
TOKEN=""
if [ -f .env ]; then
  TOKEN="$(grep -E '^PAIRING_TOKEN=' .env | tail -n 1 | cut -d= -f2- | tr -d ' \t\r\n' | sed -e 's/^"//' -e 's/"$//' -e "s/^'//" -e "s/'$//" || true)"
fi
if [ -z "$TOKEN" ]; then
  TOKEN="$(tr -d ' \t\r\n' < "$DATA_DIR/token.txt" 2>/dev/null || true)"
fi
[ -n "$URL" ] || { echo "URL tunnel belum ada. Jalankan ./run.sh atau ./start-tunnel.sh dulu." >&2; exit 1; }
[ -n "$TOKEN" ] || { echo "Token belum ada. Jalankan backend sekali dulu." >&2; exit 1; }
enc() { python3 -c 'import sys,urllib.parse; print(urllib.parse.quote(sys.argv[1], safe=""))' "$1"; }
echo "agen-default://pair?url=$(enc "$URL")&token=$(enc "$TOKEN")"
