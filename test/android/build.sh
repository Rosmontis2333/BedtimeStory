#!/bin/bash
set -eu
cd "$(dirname "$0")"
tools="${TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
platform="${PLATFORM:-$ANDROID_HOME/platforms/android-35/android.jar}"
mkdir -p ../../out
stage=$(mktemp -d "$PWD/../../out/check.XXXXXX")
trap 'rm -rf "$stage"' EXIT
javac -source 8 -target 8 -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$stage" Checks.java
jar cf "$stage/check.jar" -C "$stage" me
"$tools/d8" --min-api 30 --lib "$platform" --output "$stage" "$stage/check.jar"
"$tools/aapt2" link -I "$platform" --manifest AndroidManifest.xml -o "$stage/test.apk"
(cd "$stage" && zip -q test.apk classes.dex)
"$tools/apksigner" sign --ks "$SIGN_STORE" --ks-pass "file:$PASS_FILE" --out ../../out/check.apk "$stage/test.apk"
