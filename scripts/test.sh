#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$REPO_ROOT"

resolve_java_home() {
  local raw="$1"
  if command -v cygpath >/dev/null 2>&1; then
    cygpath -u "$raw"
  else
    printf '%s\n' "$raw"
  fi
}

find_jdk_bin() {
  local base="$1"
  local tool="$2"
  if [ -x "$base/bin/$tool" ]; then
    printf '%s\n' "$base/bin/$tool"
  elif [ -x "$base/bin/$tool.exe" ]; then
    printf '%s\n' "$base/bin/$tool.exe"
  else
    return 1
  fi
}

if [ -n "${JAVA_HOME:-}" ]; then
  JAVA_HOME_POSIX="$(resolve_java_home "$JAVA_HOME")"
  JAVA_HOME_POSIX="${JAVA_HOME_POSIX%/}"
  JAVAC="$(find_jdk_bin "$JAVA_HOME_POSIX" javac || true)"
  JAVA="$(find_jdk_bin "$JAVA_HOME_POSIX" java || true)"
  if [ -z "$JAVAC" ] || [ -z "$JAVA" ]; then
    echo "Error: JAVA_HOME ('$JAVA_HOME') no contiene javac y java en bin/." >&2
    exit 1
  fi
else
  JAVAC="$(command -v javac || true)"
  JAVA="$(command -v java || true)"
  if [ -z "$JAVAC" ] || [ -z "$JAVA" ]; then
    echo "Error: no se encontró javac o java en PATH y JAVA_HOME no está definido." >&2
    exit 1
  fi
fi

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
