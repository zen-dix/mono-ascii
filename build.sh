#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
JAVA_HOME="/data/user/0/com.agy/files/usr/lib/jvm/java-17-openjdk"
JAVA="$JAVA_HOME/bin/java"
JAVAC="$JAVA_HOME/bin/javac"
KEYTOOL="$JAVA_HOME/bin/keytool"
AAPT2="/data/user/0/com.agy/files/usr/bin/aapt2"
ANDROID_JAR="/data/user/0/com.agy/files/android-sdk/platforms/android-35/android.jar"
D8_JAR="$ROOT/.tools/extracted/data/data/com.termux/files/usr/share/java/d8.jar"
APKSIGNER_JAR="$ROOT/.tools/extracted/data/data/com.termux/files/usr/share/java/apksigner.jar"

BUILD="$ROOT/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/res_flat" "$BUILD/gen" "$BUILD/obj" "$BUILD/dex" "$BUILD/out"

echo "[1/6] Compiling resources with aapt2..."
find "$ROOT/res" -type f -print0 | xargs -0 "$AAPT2" compile -o "$BUILD/res_flat"

echo "[2/6] Linking resources & generating R.java..."
"$AAPT2" link \
  --proto-format \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code 15 \
  --version-name "2.3.1" \
  -o "$BUILD/linked_proto.apk" \
  "$BUILD"/res_flat/*.flat

# Link binary resources APK directly for Android installer
"$AAPT2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code 15 \
  --version-name "2.3.1" \
  -o "$BUILD/base.apk" \
  "$BUILD"/res_flat/*.flat

echo "[3/6] Compiling Java sources..."
find "$ROOT/src" "$BUILD/gen" -name "*.java" > "$BUILD/sources.txt"
"$JAVAC" \
  --release 11 \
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
KEYSTORE="$ROOT/.tools/debug.jks"
if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass android \
    -keypass android \
    -alias monoascii \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=MONO ASCII, OU=Studio, O=MonoAscii, L=Earth, S=NA, C=US"
fi

FINAL_APK="$BUILD/out/mono-ascii-widgets-v2.3.1.apk"
"$JAVA" -jar "$APKSIGNER_JAR" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --ks-key-alias monoascii \
  --out "$FINAL_APK" \
  "$BUILD/aligned.apk"

"$JAVA" -jar "$APKSIGNER_JAR" verify --verbose "$FINAL_APK"
ls -lh "$FINAL_APK"
