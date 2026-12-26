#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
# shellcheck source=scripts/lib/jdk.sh
source "$SCRIPT_DIR/lib/jdk.sh"
cd "$REPO_ROOT"

JAVAC="$(resolve_jdk_tool javac)"
JAVA="$(resolve_jdk_tool java)"

MAIN_DIR="app/src/main/java/com/s23plus/camera"
TEST_DIR="app/src/test/java/com/s23plus/camera"
OUT_DIR="build/test-classes"

shopt -s nullglob

PURE_SOURCES=()
for src in "$MAIN_DIR"/*.java; do
  if ! grep -Eq '^import (static )?android' "$src"; then
    PURE_SOURCES+=("$src")
  fi
done

if [ "${#PURE_SOURCES[@]}" -eq 0 ]; then
  echo "Error: no se encontraron fuentes Java puras en $MAIN_DIR." >&2
  exit 1
fi

TEST_SOURCES=()
for tst in "$TEST_DIR"/*Test.java; do
  TEST_SOURCES+=("$tst")
done

if [ "${#TEST_SOURCES[@]}" -eq 0 ]; then
  echo "Error: no se encontraron pruebas (*Test.java) en $TEST_DIR." >&2
  exit 1
fi

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

echo "Compilando ${#PURE_SOURCES[@]} fuentes puras y ${#TEST_SOURCES[@]} suites..."
"$JAVAC" -encoding UTF-8 -d "$OUT_DIR" "${PURE_SOURCES[@]}" "${TEST_SOURCES[@]}"

for tst in "${TEST_SOURCES[@]}"; do
  class_name="$(basename "$tst" .java)"
  echo "Ejecutando ${class_name}..."
  "$JAVA" -cp "$OUT_DIR" "com.s23plus.camera.${class_name}"
done

echo "${#TEST_SOURCES[@]} suites OK"
