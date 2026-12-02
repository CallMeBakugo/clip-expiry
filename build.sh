#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to an Android SDK containing platform 36}"
bt="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/36.0.0}"
platform="$ANDROID_HOME/platforms/android-36/android.jar"
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
mkdir -p "$build/gen" "$build/classes" "$build/dex" dist
"$bt/aapt2" compile --dir res -o "$build/resources.zip"
"$bt/aapt2" link -I "$platform" --manifest AndroidManifest.xml --java "$build/gen" \
    -o "$build/base.apk" "$build/resources.zip"
find src "$build/gen" -name '*.java' | sort >"$build/sources"
javac --release 8 -classpath "$platform" -d "$build/classes" @"$build/sources"
jar cf "$build/classes.jar" -C "$build/classes" .
"$bt/d8" --release --min-api 28 --lib "$platform" --output "$build/dex" "$build/classes.jar"
(cd "$build/dex" && zip -q -X "$build/base.apk" classes.dex)
"$bt/zipalign" -f 4 "$build/base.apk" dist/clip-expiry-unsigned.apk
