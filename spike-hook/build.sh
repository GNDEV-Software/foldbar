#!/bin/bash
# Throwaway spike build: no Gradle, just the SDK tools.
set -euo pipefail
cd "$(dirname "$0")"

export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export PATH="$JAVA_HOME/bin:$PATH"
SDK=/opt/homebrew/share/android-commandlinetools
BT=$SDK/build-tools/36.1.0
JAR=$SDK/platforms/android-36/android.jar

rm -rf build && mkdir -p build/stubs build/classes build/dex

javac -nowarn -source 11 -target 11 -cp "$JAR" -d build/stubs $(find stubs -name '*.java')
javac -nowarn -source 11 -target 11 -cp "$JAR:build/stubs" -d build/classes $(find src -name '*.java')

"$BT/d8" --release --min-api 33 --lib "$JAR" --classpath build/stubs \
    --output build/dex $(find build/classes -name '*.class')

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk --manifest AndroidManifest.xml -I "$JAR" -A assets build/res.zip
zip -qj build/base.apk build/dex/classes.dex

"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
"$BT/apksigner" sign --ks ~/.android/debug.keystore --ks-pass pass:android \
    --out build/swipe-hook-spike.apk build/aligned.apk

echo "built build/swipe-hook-spike.apk"
unzip -l build/swipe-hook-spike.apk
