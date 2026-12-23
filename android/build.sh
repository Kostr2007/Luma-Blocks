#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME}"
tools="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-36/android.jar"
out=out
rm -rf "$out"
mkdir -p "$out"/{classes,gen,assets,dex,tests}
cp ../assets/{dusk,medals,prism,aurora}.webp "$out/assets/"
javac -encoding UTF-8 -d "$out/tests" src/{Game,Glass,Journey}.java qa/Checks.java
java -ea -cp "$out/tests" io.github.kostr2007.luma.Checks
"$tools/aapt2" compile --dir res -o "$out/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest AndroidManifest.xml --java "$out/gen" \
    -A "$out/assets" -o "$out/app.apk" "$out/resources.zip"
javac -encoding UTF-8 --release 8 -classpath "$platform" -d "$out/classes" \
    src/*.java "$out/gen/io/github/kostr2007/luma/R.java"
jar cf "$out/classes.jar" -C "$out/classes" .
"$tools/d8" --min-api 26 --lib "$platform" --output "$out/dex" "$out/classes.jar"
(cd "$out/dex" && zip -q -0 ../app.apk classes.dex)
"$tools/zipalign" -f -p 4 "$out/app.apk" "$out/Luma-Blocks-unsigned.apk"
"$tools/aapt" dump badging "$out/Luma-Blocks-unsigned.apk"
