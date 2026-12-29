#!/usr/bin/env bash
# 25.0 rilis OTA: taruh APK terbaru + update.json ke data/ backend supaya
# GET /api/update, /api/update/check, /api/update/update.json,
# /api/update/apk menyajikannya ke APK (Pengaturan -> Cek update).
# Pakai: ./release-ota.sh <path.apk> <versionCode> <versionName> [catatan]
# DATA_DIR bisa dioverride (default ./data di samping script ini).
set -euo pipefail
cd "$(dirname "$0")"
APK="${1:?pakai: release-ota.sh <path.apk> <versionCode> <versionName> [catatan]}"
VC="${2:?versionCode wajib}"
VN="${3:?versionName wajib}"
NOTES="${4:-Agen Default $VN}"
DATA="${DATA_DIR:-$PWD/data}"
[ -f "$APK" ] || { echo "APK tidak ada: $APK" >&2; exit 1; }
mkdir -p "$DATA"
cp "$APK" "$DATA/update.apk"
SHA="$(sha256sum "$DATA/update.apk" | awk '{print $1}')"
BYTES="$(stat -c %s "$DATA/update.apk")"
python3 - "$DATA/update.json" "$VC" "$VN" "$NOTES" "$SHA" "$BYTES" <<'PY'
import json, sys
path, vc, vn, notes, sha, byt = sys.argv[1:7]
json.dump({"versionCode": int(vc), "versionName": vn,
           "apkUrl": "/api/update/apk", "notes": notes,
           "sha256": sha, "bytes": int(byt)}, open(path, "w"), indent=2)
print(open(path).read())
PY
echo "OTA siap: $DATA/update.apk ($BYTES byte, sha256 $SHA)"
