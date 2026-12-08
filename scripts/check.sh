#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")/.."

if [ -z "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ] && ! grep -qs '^sdk\.dir=' local.properties; then
    echo "Android SDK not found: checking shared and server modules only."
    set -- -Pmnema.serverOnly=true "$@"
fi

if ! command -v npm >/dev/null 2>&1; then
    echo "npm not found: building the desktop app without the bundled browser extension."
    set -- -Pmnema.withoutBrowserExtension=true "$@"
fi

exec ./gradlew checkArchitecture jvmTest test "$@"
