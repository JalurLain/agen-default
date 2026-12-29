#!/bin/bash
# Build APK native "Agen Default" di server sendiri (server-agen-01 / Linux x86_64).
# Idempoten: toolchain diunduh sekali ke ./toolchain bila belum ada.
# Override lokal: JAVA_HOME=... SDK_DIR=... ./build-server.sh
set -euo pipefail
cd "$(dirname "$0")"
TC="$PWD/toolchain"; mkdir -p "$TC" dist build/classes build/gen

# --- JDK 17 ---
if [ -z "${JAVA_HOME:-}" ]; then
  if [ ! -x "$TC/jdk17/bin/javac" ]; then
    echo "Unduh Temurin JDK 17..."
    curl -fL -o "$TC/jdk.tar.gz" "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
    mkdir -p "$TC/jdk17" && tar -xzf "$TC/jdk.tar.gz" -C "$TC/jdk17" --strip-components=1
  fi
  JAVA_HOME="$TC/jdk17"
fi
export JAVA_HOME; export PATH="$JAVA_HOME/bin:$PATH"

# --- Android SDK platform 34 + build-tools 34 ---
SDK="${SDK_DIR:-$TC/sdk}"; BT="$SDK/build-tools/34.0.0"; JAR="$SDK/platforms/android-34/android.jar"
if [ ! -x "$BT/aapt2" ] || [ ! -f "$JAR" ]; then
  echo "Unduh Android cmdline-tools..."
  curl -fL -o "$TC/cmdtools.zip" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  mkdir -p "$SDK/cmdline-tools/latest" && (cd "$SDK/cmdline-tools/latest" && unzip -qo "$TC/cmdtools.zip" && mv cmdline-tools/* . 2>/dev/null || true)
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
  "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-34" "build-tools;34.0.0"
fi

# --- Build ---
rm -rf build && mkdir -p build/classes build/gen
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml \
  --java build/gen -A assets --min-sdk-version 24 --target-sdk-version 34 build/res.zip
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 -classpath "$JAR" -d build/classes \
  $(find src build/gen -name '*.java')
"$BT/d8" --lib "$JAR" --min-api 24 --output build $(find build/classes -name '*.class')
(cd build && zip -q unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Agen Default Debug,O=pengguna,C=ID" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out dist/agen-default-debug.apk build/aligned.apk

# --- Verifikasi ---
"$BT/apksigner" verify --verbose dist/agen-default-debug.apk
"$BT/aapt2" dump badging dist/agen-default-debug.apk | sed -n '1,5p'
if grep -rqi "webview" src res AndroidManifest.xml; then echo "GAGAL: WebView ditemukan"; exit 1; fi
echo "WebView: bersih"
ls -lh dist/agen-default-debug.apk; sha256sum dist/agen-default-debug.apk
