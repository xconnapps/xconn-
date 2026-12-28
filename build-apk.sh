#!/usr/bin/env bash
# Manual debug APK build using only JDK + Android SDK build-tools.
# (Gradle files are also provided for Android Studio; this script avoids
#  downloading the Android Gradle Plugin in restricted-network environments.)
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/workspace/tools/android-sdk}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
OUT="app/build/manual"
rm -rf "$OUT"
mkdir -p "$OUT/compiled-res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== aapt2 compile =="
find app/src/main/res -type f | while read -r f; do
  "$BT/aapt2" compile "$f" -o "$OUT/compiled-res"
done

echo "== aapt2 link =="
"$BT/aapt2" link \
  --manifest app/src/main/AndroidManifest.xml \
  -A app/src/main/assets \
  -I "$ANDROID_JAR" \
  --java "$OUT/gen" \
  --min-sdk-version 21 --target-sdk-version 34 \
  --version-code 31 --version-name 1.10.17 \
  -o "$OUT/unsigned.apk" \
  "$OUT"/compiled-res/*.flat

echo "== javac =="
find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$ANDROID_JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt"

echo "== r8 (obfuscate + shrink) =="
# R8 ships inside build-tools' d8.jar, so no extra download is needed
# locally or in CI. Rules keep manifest components; all other class,
# method and field names are renamed.
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$JAVA_HOME/bin/java" -Xmx512m -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
  --release --min-api 21 --lib "$ANDROID_JAR" \
  --pg-conf app/proguard-rules.pro \
  --output "$OUT/dex" @"$OUT/classes.txt"

echo "== package =="
cp "$OUT/unsigned.apk" "$OUT/with-dex.apk"
(cd "$OUT/dex" && zip -q ../with-dex.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/with-dex.apk" "$OUT/aligned.apk"

# Persistent signing key: in-place updates require the SAME key every
# release, so the keystore lives outside the wiped build output dir and
# is never committed to GitHub (see .gitignore). Back it up safely.
KEYSTORE="${KEYSTORE:-$PWD/debug.keystore}"
if [ ! -f "$KEYSTORE" ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Xconn,C=SA" >/dev/null 2>&1
fi
mkdir -p app/build/outputs/apk/debug
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out app/build/outputs/apk/debug/app-debug.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose app/build/outputs/apk/debug/app-debug.apk
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
