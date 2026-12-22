#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
tools=${TOOLS_DIR:-$PWD}
out=${OUT_DIR:-$PWD/build}
mkdir -p "$out"
export PATH="$tools/android-15:$PATH"
sdk="$tools/android-35/android.jar"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/dex" "$tmp/tests"
compile() {
    java -jar "$tools/ecj.jar" -1.8 -proc:none -encoding UTF-8 "$@"
}
src=app/src/main/java/pocket/pad
compile -d "$tmp/tests" "$src/Gestures.java" "$src/Reports.java" tests/*.java
java -ea -cp "$tmp/tests" pocket.pad.GesturesTest
java -ea -cp "$tmp/tests" pocket.pad.ReportsTest
compile -bootclasspath "$sdk:$tools/android-15/core-lambda-stubs.jar" -d "$tmp/classes" "$src"/*.java
d8 --lib "$sdk" --min-api 28 --output "$tmp/dex" "$tmp"/classes/pocket/pad/*.class
aapt2 compile --dir app/src/main/res -o "$tmp/res.zip"
aapt2 link -I "$sdk" --manifest app/src/main/AndroidManifest.xml -o "$tmp/base.apk" "$tmp/res.zip"
zip -jq "$tmp/base.apk" "$tmp/dex/classes.dex"
zipalign -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
apksigner sign --ks "$tools/test.p12" --ks-pass pass:android --v4-signing-enabled false --out "$out/Pad.apk" "$tmp/aligned.apk"
apksigner verify --verbose "$out/Pad.apk"
aapt dump badging "$out/Pad.apk" | head
