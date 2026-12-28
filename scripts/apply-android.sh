#!/usr/bin/env bash
# Copies our Kotlin sources into the Android project that `tauri android init`
# generated. Run this after `npm run android:init`.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PKG_DIR="$ROOT/src-tauri/gen/android/app/src/main/java/com/freebuff/ytadblock"

if [ ! -d "$PKG_DIR" ]; then
  echo "Android project not found at $PKG_DIR" >&2
  echo "Run 'npm run android:init' first." >&2
  exit 1
fi

cp "$ROOT/android/app/src/main/java/com/freebuff/ytadblock/"*.kt "$PKG_DIR/"

echo "Installed Kotlin sources into $PKG_DIR"
ls -1 "$PKG_DIR"
