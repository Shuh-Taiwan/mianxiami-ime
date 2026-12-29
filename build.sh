#!/usr/bin/env bash
# Build the APK with only a JDK + Android SDK build-tools (no Gradle).
# Requires: JAVA_HOME (JDK 17) and ANDROID_SDK_ROOT containing
#   platforms/android-34/android.jar
#   build-tools/34.0.0/{aapt2,d8,zipalign,apksigner}
set -euo pipefail
cd "$(dirname "$0")"

: "${JAVA_HOME:?set JAVA_HOME to a JDK 17}"
: "${ANDROID_SDK_ROOT:?set ANDROID_SDK_ROOT to the Android SDK}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
OUT="${1:-./MianxiamiIME-0.4.8.apk}"
mkdir -p "$(dirname "$OUT")"

rm -rf build && mkdir -p build/gen build/classes build/dex

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java build/gen \
  build/res.zip

find src build/gen -name '*.java' > build/sources.txt
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 \
  --output build/dex $(find build/classes -name '*.class')

cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes.dex)

"$BT/zipalign" -f 4 build/with-dex.apk build/aligned.apk

if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore \
    -storepass android -keypass android -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Mianxiami IME, O=Local, C=TW" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out "$OUT" build/aligned.apk
"$BT/apksigner" verify --verbose "$OUT"
echo "APK: $OUT"
