#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/antigravity/LiquidGlassLauncher"
APP_SRC="$PROJECT_DIR/app/src/main"
BUILD_DIR="$PROJECT_DIR/build"
SDK="/opt/android-sdk"
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
OUT_APK="$PROJECT_DIR/LiquidGlass-Launcher-Universal-v1.0.apk"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/compiled_res" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

echo "[1/6] Compiling resources with aapt2..."
"$BT/aapt2" compile --dir "$APP_SRC/res" -o "$BUILD_DIR/compiled_res.zip"

echo "[2/6] Linking resources & generating R.java..."
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$APP_SRC/AndroidManifest.xml" \
  --java "$BUILD_DIR/gen" \
  --min-sdk-version 21 \
  --target-sdk-version 35 \
  --version-code 1 \
  --version-name "1.0.0" \
  -o "$BUILD_DIR/unsigned.apk" \
  "$BUILD_DIR/compiled_res.zip"

echo "[3/6] Compiling Java sources (Java 8 bytecode for universal Android compatibility)..."
find "$APP_SRC/java" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
javac \
  -source 1.8 -target 1.8 \
  -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD_DIR/classes" \
  @"$BUILD_DIR/sources.txt"

echo "[4/6] Converting bytecode to DEX with d8..."
find "$BUILD_DIR/classes" -name "*.class" > "$BUILD_DIR/classes.txt"
"$BT/d8" \
  --release \
  --min-api 21 \
  --lib "$ANDROID_JAR" \
  --output "$BUILD_DIR/dex" \
  $(cat "$BUILD_DIR/classes.txt")

echo "[5/6] Packaging classes.dex & zipaligning..."
python3 -c "
import zipfile
with zipfile.ZipFile('$BUILD_DIR/unsigned.apk', 'a') as z:
    z.write('$BUILD_DIR/dex/classes.dex', 'classes.dex', compress_type=zipfile.ZIP_DEFLATED)
"
"$BT/zipalign" -f -p 4 "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk"

echo "[6/6] Signing APK (v1 + v2 + v3 universal signatures)..."
KEYSTORE="$PROJECT_DIR/liquidglass_release.jks"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -alias liquidglass \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -storepass liquidglass123 \
    -keypass liquidglass123 \
    -dname "CN=LiquidGlass Launcher, O=LiquidGlass, C=IN" >/dev/null 2>&1
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias liquidglass \
  --ks-pass pass:liquidglass123 \
  --key-pass pass:liquidglass123 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$OUT_APK" \
  "$BUILD_DIR/aligned.apk"

echo "=== VERIFYING APK ==="
"$BT/apksigner" verify --verbose "$OUT_APK"
"$BT/zipalign" -c -v 4 "$OUT_APK" | tail -n 5
"$BT/aapt2" dump badging "$OUT_APK" | head -n 30
ls -lh "$OUT_APK"
echo "BUILD SUCCESS: $OUT_APK"
