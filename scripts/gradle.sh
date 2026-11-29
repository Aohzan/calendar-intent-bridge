#!/usr/bin/env bash
# Run the Gradle wrapper with the local Android SDK, or in an Android SDK
# container (Podman or Docker) when the machine has none.
# Usage: scripts/gradle.sh <tasks...>
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ -n "${ANDROID_HOME:-}" ]] || grep -qs '^sdk\.dir=' local.properties; then
	exec ./gradlew "$@"
fi

engine="$(command -v podman || command -v docker || true)"
if [[ -z "${engine}" ]]; then
	echo "No Android SDK (ANDROID_HOME, local.properties) and no container engine." >&2
	exit 1
fi
image="${ANDROID_SDK_IMAGE:-ghcr.io/cirruslabs/android-sdk:36}"
cache="${XDG_CACHE_HOME:-$HOME/.cache}/calendar-bridge-gradle"
mkdir -p "${cache}"
# Root in a rootless Podman container is the calling user: the build output
# stays owned by them, and AGP can install missing SDK packages.
exec "${engine}" run --rm -v "$PWD:/work:Z" -v "${cache}:/gradle:Z" -e GRADLE_USER_HOME=/gradle \
	-w /work "${image}" ./gradlew --no-daemon "$@"
