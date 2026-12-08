#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")/.."
root=$(pwd)
output="$root/build/release"
release_time=$(date -u -d "@${SOURCE_DATE_EPOCH:-0}" +%Y-%m-%dT%H:%M:%SZ)

app_version=$(sed -n 's/^[[:space:]]*version = "\([^"-]*\).*"/\1/p' build.gradle.kts | head -n 1)
signed_extension="client/browser-extension/signed/mnema-$app_version.xpi"

has_android_sdk() {
    [ -n "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ] || grep -qs '^sdk\.dir=' local.properties
}

build_into() {
    source_dir=$1
    target_dir=$2
    extension_flag=""
    if [ ! -f "$source_dir/$signed_extension" ] && ! command -v npm >/dev/null 2>&1; then
        echo "No signed browser extension for $app_version and no npm: the desktop app is built without the extension."
        extension_flag="-Pmnema.withoutBrowserExtension=true"
    fi
    if has_android_sdk; then
        set -- $extension_flag cyclonedxBom :server:vault:app:distTar :client:app:desktop:packageUberJarForCurrentOS :client:app:android:assembleRelease
    else
        echo "Android SDK not found: releasing the server only."
        set -- -Pmnema.serverOnly=true cyclonedxBom :server:vault:app:distTar
    fi
    (cd "$source_dir" && ./gradlew --no-daemon --no-build-cache --console=plain "$@")
    rm -rf "$target_dir"
    mkdir -p "$target_dir"
    cp "$source_dir"/server/vault/app/build/distributions/*.tar "$target_dir"/
    sed "0,/\"timestamp\" : \"[^\"]*\"/s//\"timestamp\" : \"$release_time\"/" "$source_dir"/build/reports/cyclonedx/bom.json > "$target_dir"/mnema-sbom.json
    for jar in "$source_dir"/client/app/desktop/build/compose/jars/*.jar; do
        [ -e "$jar" ] && cp "$jar" "$target_dir"/
    done
    if [ -f "$source_dir/$signed_extension" ]; then
        cp "$source_dir/$signed_extension" "$target_dir/mnema-browser-extension-$app_version.xpi"
    fi
    for apk in "$source_dir"/client/app/android/build/outputs/apk/release/*.apk; do
        [ -e "$apk" ] && cp "$apk" "$target_dir"/
    done
    (cd "$target_dir" && sha256sum -- * > SHA256SUMS)
}

copy_sources() {
    mkdir -p "$1"
    tar --exclude='./build' --exclude='*/build' --exclude='./.gradle' --exclude='*/.gradle' --exclude='*/node_modules' \
        --exclude='./.kotlin' --exclude='./.git' --exclude='./.idea' --exclude='./local.properties' -cf - . | (cd "$1" && tar xf -)
}

if [ "${1:-}" = "--verify" ]; then
    scratch=$(mktemp -d)
    copy_sources "$scratch/first"
    copy_sources "$scratch/second"
    build_into "$scratch/first" "$scratch/first-release"
    build_into "$scratch/second" "$scratch/second-release"
    if diff "$scratch/first-release/SHA256SUMS" "$scratch/second-release/SHA256SUMS"; then
        echo "Both builds produced identical artifacts."
    else
        echo "The builds differ." >&2
        exit 1
    fi
    exit 0
fi

build_into "$root" "$output"
echo "Release artifacts and SHA256SUMS are in $output"
