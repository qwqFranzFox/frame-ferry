#!/usr/bin/env bash
# Build + sign the A6300 USB probe APK without Gradle.
# Chain: aapt2 link -> javac -> d8 -> zip -> zipalign -> apksigner
# Requires: Android SDK build-tools + platforms (see AGENTS.md).
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/36.0.0"
PLATFORM="$SDK/platforms/android-36/android.jar"
[ -x "$BT/aapt2" ] || { echo "no aapt2 in $BT" >&2; exit 1; }
[ -f "$PLATFORM" ] || { echo "no $PLATFORM" >&2; exit 1; }

MIN_SDK=21
TARGET_SDK=34
OUT=a6300-probe.apk

rm -rf build/classes build/classes.dex build/base.apk build/aligned.apk
RESZIP=$( [ -d res ] && echo yes )
mkdir -p build/classes

echo "== aapt2 compile"
rm -f build/res.zip
if [ -d res ]; then
    "$BT/aapt2" compile --dir res -o build/res.zip
fi

echo "== aapt2 link"
"$BT/aapt2" link -o build/base.apk \
    -I "$PLATFORM" --manifest AndroidManifest.xml ${RESZIP:+build/res.zip} \
    --min-sdk-version "$MIN_SDK" --target-sdk-version "$TARGET_SDK" \
    --version-code 2 --version-name 2.0

echo "== javac"
find src -name '*.java' > build/sources.txt
javac --release 11 -classpath "$PLATFORM" -d build/classes @build/sources.txt

echo "== d8"
"$BT/d8" --min-api "$MIN_SDK" --lib "$PLATFORM" --output build \
    $(find build/classes -name '*.class')

echo "== keystore"
if [ ! -f build/debug.keystore ]; then
    keytool -genkeypair -keystore build/debug.keystore -alias androiddebugkey \
        -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
    echo "   generated build/debug.keystore"
fi

echo "== package + align + sign"
cp build/base.apk build/unsigned.apk
(cd build && zip -q -j unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks build/debug.keystore \
    --ks-pass pass:android --key-pass pass:android \
    --out "$OUT" build/aligned.apk

"$BT/apksigner" verify --print-certs "$OUT" | head -5
ls -l "$OUT"
echo "OK  $OUT"
