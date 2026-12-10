#!/usr/bin/env bash
# Builds and signs the Apex Racer APK with the plain Android SDK tools.
# No Gradle needed.
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-/tmp/tools/jdk-17.0.21.1+2}"
SDK="${ANDROID_SDK_ROOT:-/tmp/tools/sdk}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
OUT="build"
export PATH="$JAVA_HOME/bin:$PATH"

if [ ! -x "$BT/aapt2" ]; then
  echo "Android SDK build tools not found at $BT"
  echo "Set ANDROID_SDK_ROOT to a directory with build-tools/34.0.0 and platforms/android-34"
  exit 1
fi

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT/res" dist

echo "== resources =="
"$BT/aapt2" compile --dir res -o "$OUT/res/resources.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  -R "$OUT/res/resources.zip" \
  --java "$OUT/gen" \
  --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 1 --version-name 1.0.0 \
  --auto-add-overlay

echo "== java =="
find src -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" --release 11 -nowarn \
  -classpath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== dex =="
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --release --min-api 24 --lib "$PLATFORM" \
  --output "$OUT/dex" @"$OUT/classes.txt"

echo "== package =="
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X "../unsigned.apk" classes.dex)

if [ ! -f keystore.jks ]; then
  echo "== keystore =="
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore keystore.jks -storepass apexracer \
    -keypass apexracer -alias apex -keyalg RSA -keysize 2048 -validity 12000 \
    -dname "CN=Apex Racer, O=Freebuff, C=IN" >/dev/null 2>&1
fi

"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks keystore.jks --ks-pass pass:apexracer \
  --key-pass pass:apexracer --ks-key-alias apex \
  --out dist/ApexRacer.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs dist/ApexRacer.apk | sed -n '1,5p'

ls -lh dist/ApexRacer.apk
echo "APK ready: dist/ApexRacer.apk"
