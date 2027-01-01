#!/usr/bin/env bash
# Downloads a self-contained JDK 17 + Android SDK platform 35 + build-tools 35.0.0
# into .tools/ so build.sh works on a regular Linux x86_64 machine without root.
# Usage: bash tools/setup-toolchain.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLS="${MONO_ASCII_TOOLS:-$ROOT/.tools}"
TMP="$TOOLS/.download"
JDK_DIR="$TOOLS/jdk17"
SDK_DIR="$TOOLS/android-sdk"

JDK_API="https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
PLATFORM_URL="https://dl.google.com/android/repository/platform-35_r02.zip"
BUILD_TOOLS_URL="https://dl.google.com/android/repository/build-tools_r35_linux.zip"

mkdir -p "$TOOLS" "$TMP"

fetch() {
  local url="$1" out="$2"
  echo "[fetch] $url"
  curl -fL --retry 5 --retry-delay 2 --connect-timeout 20 -C - -o "$out" "$url"
}

extract_zip() {
  local zip="$1" dest="$2"
  mkdir -p "$dest"
  if command -v unzip >/dev/null 2>&1; then
    unzip -q -o "$zip" -d "$dest"
  else
    python3 - "$zip" "$dest" <<'PY'
import os, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    for info in z.infolist():
        z.extract(info, sys.argv[2])
        mode = (info.external_attr >> 16) & 0o777
        if mode and not info.is_dir():
            p = os.path.join(sys.argv[2], info.filename)
            if os.path.exists(p):
                os.chmod(p, mode)
PY
  fi
}

ARCH="$(uname -m)"
if [ "$ARCH" != "x86_64" ]; then
  echo "Unsupported architecture: $ARCH (this script supports x86_64)" >&2
  exit 1
fi

# --- 1. JDK 17 -------------------------------------------------------------
if [ ! -x "$JDK_DIR/bin/javac" ]; then
  echo "[1/3] Downloading Temurin JDK 17..."
  fetch "$JDK_API" "$TMP/jdk17.tar.gz"
  rm -rf "$TMP/jdk_extract" "$JDK_DIR"
  mkdir -p "$TMP/jdk_extract"
  tar -xzf "$TMP/jdk17.tar.gz" -C "$TMP/jdk_extract"
  JEXTRACT="$(find "$TMP/jdk_extract" -maxdepth 1 -mindepth 1 -type d | head -1)"
  mv "$JEXTRACT" "$JDK_DIR"
  rm -rf "$TMP/jdk_extract" "$TMP/jdk17.tar.gz"
else
  echo "[1/3] JDK 17 already present at $JDK_DIR"
fi

# --- 2. Android platform 35 (android.jar) ----------------------------------
if [ ! -f "$SDK_DIR/platforms/android-35/android.jar" ]; then
  echo "[2/3] Downloading Android platform 35..."
  fetch "$PLATFORM_URL" "$TMP/platform-35.zip"
  rm -rf "$TMP/platform_extract" "$SDK_DIR/platforms/android-35"
  extract_zip "$TMP/platform-35.zip" "$TMP/platform_extract"
  ANDROID_JAR_PATH="$(find "$TMP/platform_extract" -maxdepth 3 -name android.jar -type f | head -1)"
  if [ -z "$ANDROID_JAR_PATH" ]; then
    echo "ERROR: android.jar not found in platform archive" >&2
    exit 1
  fi
  PLATFORM_ROOT="$(dirname "$ANDROID_JAR_PATH")"
  mkdir -p "$SDK_DIR/platforms"
  mv "$PLATFORM_ROOT" "$SDK_DIR/platforms/android-35"
  rm -rf "$TMP/platform_extract" "$TMP/platform-35.zip"
else
  echo "[2/3] Android platform 35 already present"
fi

# --- 3. Android build-tools 35.0.0 -----------------------------------------
if [ ! -x "$SDK_DIR/build-tools/35.0.0/aapt2" ] || [ ! -f "$SDK_DIR/build-tools/35.0.0/lib/d8.jar" ]; then
  echo "[3/3] Downloading Android build-tools 35.0.0..."
  fetch "$BUILD_TOOLS_URL" "$TMP/build-tools-35.zip"
  rm -rf "$TMP/bt_extract" "$SDK_DIR/build-tools/35.0.0"
  extract_zip "$TMP/build-tools-35.zip" "$TMP/bt_extract"
  AAPT2_PATH="$(find "$TMP/bt_extract" -maxdepth 3 -name aapt2 -type f | head -1)"
  if [ -z "$AAPT2_PATH" ]; then
    echo "ERROR: aapt2 not found in build-tools archive" >&2
    exit 1
  fi
  BT_ROOT="$(dirname "$AAPT2_PATH")"
  mkdir -p "$SDK_DIR/build-tools"
  mv "$BT_ROOT" "$SDK_DIR/build-tools/35.0.0"
  find "$SDK_DIR/build-tools/35.0.0" -type f -exec chmod u+x {} +
  rm -rf "$TMP/bt_extract" "$TMP/build-tools-35.zip"
else
  echo "[3/3] Android build-tools 35.0.0 already present"
fi

rm -rf "$TMP"

echo
echo "Toolchain ready:"
"$JDK_DIR/bin/java" -version 2>&1 | head -1
"$SDK_DIR/build-tools/35.0.0/aapt2" version
echo "JAVA_HOME=$JDK_DIR"
echo "ANDROID_HOME=$SDK_DIR"
echo "Now run: bash build.sh"
