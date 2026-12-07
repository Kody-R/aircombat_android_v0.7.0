#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
GODOT="${GODOT:-godot}"
command -v "$GODOT" >/dev/null || { echo 'Install Godot and configure Android export first.' >&2; exit 1; }
python3 tests/test_data.py
"$GODOT" --headless --editor --import --path .
"$GODOT" --headless --path . --script res://tests/test_simulation.gd
mkdir -p build
"$GODOT" --headless --path . --export-debug Android build/aircombat-v0.7.0-debug.apk
test -s build/aircombat-v0.7.0-debug.apk
unzip -t build/aircombat-v0.7.0-debug.apk
