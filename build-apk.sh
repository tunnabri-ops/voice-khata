#!/usr/bin/env bash
# Builds VoiceKhata.apk with aapt2 + javac + d8 (no Gradle needed).
# Needs JDK 17 and an Android SDK with platform 34 + build-tools 34.0.0.
# Point JAVA_HOME / ANDROID_HOME at them, or keep the shared local
# toolchain in ../.android-toolchain (used on the dev machine).
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -z "${JAVA_HOME:-}" ] && [ -d "$PROJECT_DIR/../.android-toolchain/jdk" ]; then
  JAVA_HOME="$PROJECT_DIR/../.android-toolchain/jdk"
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -d "$PROJECT_DIR/../.android-toolchain/sdk" ]; then
  ANDROID_HOME="$PROJECT_DIR/../.android-toolchain/sdk"
fi
export JAVA_HOME ANDROID_HOME
PATH="$JAVA_HOME/bin:$PATH"

ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
BUILD_DIR="$PROJECT_DIR/build"
KEYSTORE="$PROJECT_DIR/debug.keystore"
APK_OUT="$PROJECT_DIR/VoiceKhata.apk"

for tool in "$ANDROID_JAR" "$BUILD_TOOLS/aapt2" "$BUILD_TOOLS/d8" \
            "$BUILD_TOOLS/zipalign" "$BUILD_TOOLS/apksigner" "$JAVA_HOME/bin/javac"; do
  [ -e "$tool" ] || { echo "Missing toolchain file: $tool" >&2; exit 1; }
done

echo "==> Resources"
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$BUILD_DIR/gen"
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/res" -o "$BUILD_DIR/res.zip"

echo "==> Link"
"$BUILD_TOOLS/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJECT_DIR/AndroidManifest.xml" \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code 1 \
  --version-name 1.0.0 \
  --java "$BUILD_DIR/gen" \
  -o "$BUILD_DIR/unsigned.apk" \
  "$BUILD_DIR/res.zip"

echo "==> Compile"
find "$PROJECT_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
javac --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d "$BUILD_DIR/classes" \
  @"$BUILD_DIR/sources.txt"

echo "==> Dex"
find "$BUILD_DIR/classes" -name "*.class" > "$BUILD_DIR/classes.txt"
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 24 \
  --output "$BUILD_DIR/dex" \
  @"$BUILD_DIR/classes.txt"
(cd "$BUILD_DIR/dex" && zip -q "$BUILD_DIR/unsigned.apk" classes.dex)

echo "==> Align and sign"
"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Voice Khata Debug,O=Voice Khata,C=BD" >/dev/null 2>&1
fi
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$APK_OUT" "$BUILD_DIR/aligned.apk"

"$BUILD_TOOLS/apksigner" verify "$APK_OUT"
"$BUILD_TOOLS/aapt2" dump badging "$APK_OUT" > "$BUILD_DIR/badging.txt"
head -4 "$BUILD_DIR/badging.txt"
ls -lh "$APK_OUT"
echo "Done: $APK_OUT"
