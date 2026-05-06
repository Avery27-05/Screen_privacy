#!/usr/bin/env bash
# ============================================================
#  PrivacyGuard — Launcher Script (Linux / macOS)
# ============================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
NATIVE_DIR="$PROJECT_DIR/lib/native"
JAR="$PROJECT_DIR/target/PrivacyGuard.jar"

if [[ ! -f "$JAR" ]]; then
    echo "ERROR: $JAR not found. Run scripts/setup.sh first."
    exit 1
fi

exec java \
    -Djava.library.path="$NATIVE_DIR" \
    -Xms64m -Xmx256m \
    -jar "$JAR" "$@"
