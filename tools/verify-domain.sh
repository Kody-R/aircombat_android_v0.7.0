#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
ROOT=$PWD
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT HUP INT TERM
kotlinc domain/src/main/kotlin/aircombat/*.kt domain/src/test/kotlin/aircombat/Verification.kt -include-runtime -d "$TMP/verification.jar"
java -jar "$TMP/verification.jar" "$ROOT"
