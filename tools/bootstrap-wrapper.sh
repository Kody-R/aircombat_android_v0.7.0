#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
JAR="$ROOT/gradle/wrapper/gradle-wrapper.jar"
SHA=498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17
check() { printf '%s  %s\n' "$SHA" "$1" | sha256sum -c - >/dev/null; }
if [ -f "$JAR" ]; then check "$JAR"; exit 0; fi
TMP=$(mktemp "$JAR.XXXXXX"); trap 'rm -f "$TMP"' EXIT HUP INT TERM
curl --fail --location --retry 2 --connect-timeout 15 --output "$TMP" https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar
check "$TMP"
mv "$TMP" "$JAR"
