#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}
export PATH="${JAVA_HOME:?Set JAVA_HOME to your JDK}/bin:$sdk/build-tools/${BUILD_TOOLS:-36.0.0}:$PATH"
jar="$sdk/platforms/android-35/android.jar"
test -f "$jar"
umask 077
mkdir -p out
tmp=$(mktemp -d out/build.XXXXXX)
trap 'rm -r "$tmp"' EXIT
dest=out
if [[ "${1:-}" == release ]]; then
    dest=out/release
    mkdir -p "$dest"
    key=${KCL_KEY:?Set KCL_KEY to a dedicated signing keystore}
    pass="file:${KCL_PASS_FILE:?Set KCL_PASS_FILE to a protected file}"
    test -s "$key" && test -s "$KCL_PASS_FILE" || exit 1
elif [[ $# == 0 ]]; then
    key=out/local-debug.jks
    pass=pass:android
    if [[ ! -f "$key" ]]; then
        keytool -genkeypair -keystore "$key" -storepass android -keypass android \
            -alias debug -keyalg RSA -validity 3650 -dname CN=LocalDebug
    fi
else
    echo "Usage: bash build.sh [release]" >&2
    exit 2
fi
for app in probe dualraw smartae; do
    stage="$tmp/$app"
    mkdir -p "$stage"/{classes,assets}
    if [[ "$app" == smartae ]]; then
        { echo 'set -- apply'; cat smartae/device.sh; } > "$stage/assets/apply.sh"
    fi
    aapt2 link -I "$jar" --manifest "$app/AndroidManifest.xml" -A "$stage/assets" -o "$stage/base.apk"
    javac -encoding UTF-8 --release 8 -cp "$jar" -d "$stage/classes" "$app"/*.java
    d8 --min-api 30 --lib "$jar" --output "$stage" "$stage/classes/lab/kirincamera/$app/"*.class
    (cd "$stage" && zip -q base.apk classes.dex)
    zipalign -f 4 "$stage/base.apk" "$stage/aligned.apk"
    apksigner sign --ks "$key" --ks-pass "$pass" --out "$dest/$app.apk" "$stage/aligned.apk"
    apksigner verify "$dest/$app.apk"
    echo "Verified $dest/$app.apk"
done
