#!/usr/bin/env bash
# Builds mono-ascii-widgets APK with raw aapt2 + javac + d8 + apksigner.
#
# Toolchain resolution order:
#   JDK:     $JAVA_HOME -> .tools/jdk17 -> javac from PATH
#   SDK:     $ANDROID_HOME / $ANDROID_SDK_ROOT -> .tools/android-sdk
#   Version: android:versionCode / android:versionName from AndroidManifest.xml
#
# If the toolchain is missing run: bash tools/setup-toolchain.sh
# Optional overrides: MONO_ASCII_TOOLS, BUILD_TOOLS_VERSION,
#                     MONO_KEYSTORE, MONO_KS_PASS, MONO_KEY_PASS, MONO_KEY_ALIAS
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
TOOLS="${MONO_ASCII_TOOLS:-$ROOT/.tools}"

# --- JDK -------------------------------------------------------------------
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  JDK_HOME="$JAVA_HOME"
elif [ -x "$TOOLS/jdk17/bin/javac" ]; then
  JDK_HOME="$TOOLS/jdk17"
elif command -v javac >/dev/null 2>&1; then
  JAVAC_BIN="$(readlink -f "$(command -v javac)")"
  JDK_HOME="$(dirname "$(dirname "$JAVAC_BIN")")"
else
  echo "ERROR: javac not found. Run: bash tools/setup-toolchain.sh" >&2
  exit 1
fi
JAVA="$JDK_HOME/bin/java"
JAVAC="$JDK_HOME/bin/javac"
KEYTOOL="$JDK_HOME/bin/keytool"

# --- Android SDK -----------------------------------------------------------
SDK=""
for d in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$TOOLS/android-sdk"; do
  if [ -n "$d" ] && [ -d "$d" ]; then SDK="$d"; break; fi
done
if [ -z "$SDK" ]; then
  echo "ERROR: Android SDK not found. Run: bash tools/setup-toolchain.sh" >&2
  exit 1
fi

BT_DIR=""
if [ -n "${BUILD_TOOLS_VERSION:-}" ] && [ -d "$SDK/build-tools/$BUILD_TOOLS_VERSION" ]; then
  BT_DIR="$SDK/build-tools/$BUILD_TOOLS_VERSION"
elif [ -d "$SDK/build-tools/35.0.0" ]; then
  BT_DIR="$SDK/build-tools/35.0.0"
else
  BT_DIR="$(find "$SDK/build-tools" -maxdepth 1 -mindepth 1 -type d 2>/dev/null | sort -V | tail -1 || true)"
fi
if [ -z "$BT_DIR" ] || [ ! -d "$BT_DIR" ]; then
  echo "ERROR: Android build-tools not found in $SDK/build-tools" >&2
  exit 1
fi

AAPT2="$BT_DIR/aapt2"
D8_JAR="$BT_DIR/lib/d8.jar"
APKSIGNER_JAR="$BT_DIR/lib/apksigner.jar"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
if [ ! -f "$ANDROID_JAR" ]; then
  ANDROID_JAR="$(find "$SDK/platforms" -maxdepth 2 -name android.jar 2>/dev/null | sort -V | tail -1 || true)"
fi

for f in "$AAPT2" "$D8_JAR" "$APKSIGNER_JAR" "$ANDROID_JAR"; do
  if [ ! -f "$f" ]; then
    echo "ERROR: missing toolchain file: $f (run: bash tools/setup-toolchain.sh)" >&2
    exit 1
  fi
done

# --- Version (single source of truth: AndroidManifest.xml) -----------------
VERSION_CODE="$(sed -n 's/.*android:versionCode="\([0-9][0-9]*\)".*/\1/p' "$ROOT/AndroidManifest.xml" | head -1)"
VERSION_NAME="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$ROOT/AndroidManifest.xml" | head -1)"
VERSION_CODE="${APP_VERSION_CODE:-${VERSION_CODE:-1}}"
VERSION_NAME="${APP_VERSION_NAME:-${VERSION_NAME:-0.0}}"

BUILD="$ROOT/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/res_flat" "$BUILD/gen" "$BUILD/obj" "$BUILD/dex" "$BUILD/out"

echo "[1/6] Compiling resources with aapt2..."
find "$ROOT/res" -type f -print0 | xargs -0 "$AAPT2" compile -o "$BUILD/res_flat"

echo "[2/6] Linking resources & generating R.java..."
"$AAPT2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  -o "$BUILD/base.apk" \
  "$BUILD"/res_flat/*.flat

echo "[3/6] Compiling Java sources..."
find "$ROOT/src" "$BUILD/gen" -name "*.java" > "$BUILD/sources.txt"
"$JAVAC" \
  --release 11 \
  -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD/obj" \
  @"$BUILD/sources.txt"

echo "[4/6] Dexing with D8..."
"$JAVA" -cp "$D8_JAR" com.android.tools.r8.D8 \
  --min-api 26 \
  --lib "$ANDROID_JAR" \
  --output "$BUILD/dex" \
  $(find "$BUILD/obj" -name "*.class")

echo "[5/6] Packaging & 4-byte aligning APK..."
python3 - "$BUILD/base.apk" "$BUILD/dex/classes.dex" "$BUILD/aligned.apk" <<'PY'
import sys, zipfile, struct

base_apk, dex_path, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]

with zipfile.ZipFile(base_apk, 'r') as zin:
    entries = []
    for info in zin.infolist():
        data = zin.read(info.filename)
        entries.append((info.filename, data, info.compress_type))

with open(dex_path, 'rb') as f:
    entries.append(('classes.dex', f.read(), zipfile.ZIP_DEFLATED))

# Write zip with 4-byte alignment on STORED entries (especially resources.arsc)
with zipfile.ZipFile(out_apk, 'w') as zout:
    for name, data, ctype in entries:
        if name == 'resources.arsc':
            ctype = zipfile.ZIP_STORED
        zi = zipfile.ZipInfo(name)
        zi.compress_type = ctype
        if ctype == zipfile.ZIP_STORED:
            # Pad extra field so data starts at 4-byte boundary
            # Local file header = 30 + len(filename) + len(extra)
            cur_offset = zout.fp.tell()
            header_base = 30 + len(name.encode('utf-8'))
            rem = (cur_offset + header_base) % 4
            if rem != 0:
                pad = 4 - rem
                zi.extra = b'\x00' * pad
        zout.writestr(zi, data)
PY

echo "[6/6] Signing APK..."
KEYSTORE="${MONO_KEYSTORE:-$TOOLS/debug.jks}"
KS_PASS="${MONO_KS_PASS:-android}"
KEY_PASS="${MONO_KEY_PASS:-android}"
KEY_ALIAS="${MONO_KEY_ALIAS:-monoascii}"
mkdir -p "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass "$KS_PASS" \
    -keypass "$KEY_PASS" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=MONO ASCII, OU=Studio, O=MonoAscii, L=Earth, S=NA, C=US"
fi

FINAL_APK="$BUILD/out/mono-ascii-widgets-v${VERSION_NAME}.apk"
"$JAVA" -jar "$APKSIGNER_JAR" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" \
  --out "$FINAL_APK" \
  "$BUILD/aligned.apk"

"$JAVA" -jar "$APKSIGNER_JAR" verify --verbose "$FINAL_APK"
ls -lh "$FINAL_APK"
