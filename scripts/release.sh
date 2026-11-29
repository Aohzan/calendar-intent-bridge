#!/usr/bin/env bash
# Prepare a release: set the app version, build the signed release APK and copy
# it to dist/calendar-bridge-v<version>.apk.
# Called by semantic-release (prepareCmd) with the next version. Needs the
# Android SDK (ANDROID_HOME) and the release keystore in the environment:
# KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD.
# Usage: scripts/release.sh <version>
set -euo pipefail

version="${1:?usage: scripts/release.sh <version>}"
: "${KEYSTORE_PATH:?release keystore missing}" "${KEYSTORE_PASSWORD:?}" "${KEY_ALIAS:?}" "${KEY_PASSWORD:?}"
: "${ANDROID_HOME:?Android SDK missing}"

sed -i -E "s/^appVersionName=.*/appVersionName=${version}/" gradle.properties
grep -qx "appVersionName=${version}" gradle.properties || {
	echo "Version not set in gradle.properties" >&2
	exit 1
}

./gradlew --no-daemon assembleRelease

apk=app/build/outputs/apk/release/app-release.apk
build_tools="$(find "${ANDROID_HOME}/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
"${build_tools}/apksigner" verify --print-certs "${apk}"

rm -rf dist
mkdir dist
cp "${apk}" "dist/calendar-bridge-v${version}.apk"
echo "Built dist/calendar-bridge-v${version}.apk"
