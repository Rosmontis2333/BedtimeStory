#!/bin/bash
set -eu
cd "$(dirname "$0")"
tools="${TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
platform="${PLATFORM:-$ANDROID_HOME/platforms/android-35/android.jar}"
core="${CORE:-bellbird-v0.2.1-qcom-arm64.apk}"
echo "ebe0ed8120958468f7c5df5a4ade39587ff15f56fad872f3fe3000f78840ddc5  $core" | shasum -a 256 -c -
mkdir -p out
stage=$(mktemp -d "$PWD/out/build.XXXXXX")
trap 'rm -rf "$stage"' EXIT
mkdir "$stage/classes" "$stage/assets"
if [[ -n "${SAMPLE:-}" ]]; then cp "$SAMPLE" "$stage/assets/ros.wav"; fi
if [[ -n "${REFERENCES:-}" ]]; then
    for file in "$REFERENCES"/ros[1-8].wav; do
        if [[ -f "$file" ]]; then cp "$file" "$stage/assets/"; fi
    done
fi
unzip -q "$core" 'lib/arm64-v8a/libvoice*.so' 'lib/arm64-v8a/libQnnHtp.so' 'lib/arm64-v8a/libQnnHtpV79*.so' 'lib/arm64-v8a/libQnnSystem.so' 'lib/arm64-v8a/libonnxruntime.so' -d "$stage"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$stage/classes" src/*.java
jar cf "$stage/input.jar" -C "$stage/classes" .
"$tools/d8" --min-api 30 --lib "$platform" --output "$stage" "$stage/input.jar"
"$tools/aapt2" link -I "$platform" --manifest AndroidManifest.xml -A "$stage/assets" -o "$stage/base.apk"
(cd "$stage" && zip -q -r base.apk classes.dex lib)
python3 pack.py "${MODEL:-bellbird-model-v1-sd8elite-v79.apk}" "$stage/base.apk"
"$tools/zipalign" -f 4 "$stage/base.apk" "$stage/aligned.apk"
"$tools/apksigner" sign --ks "$SIGN_STORE" --ks-pass "file:$PASS_FILE" --out out/BedtimeStory.apk "$stage/aligned.apk"
"$tools/apksigner" verify --verbose out/BedtimeStory.apk
