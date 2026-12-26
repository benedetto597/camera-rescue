#!/usr/bin/env bash
# Utilidades compartidas para resolver rutas y binarios del JDK (JAVA_HOME o PATH).

resolve_posix_path() {
  local raw="$1"
  local converted="$raw"
  if command -v cygpath >/dev/null 2>&1; then
    converted="$(cygpath -u "$raw")"
  fi
  if [ "$converted" != "/" ]; then
    converted="${converted%/}"
  fi
  printf '%s\n' "$converted"
}

resolve_native_path() {
  local raw="$1"
  if command -v cygpath >/dev/null 2>&1; then
    cygpath -m "$raw"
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

resolve_jdk_tool() {
  local tool="$1"
  local resolved=""
  if [ -n "${JAVA_HOME:-}" ]; then
    local java_home_posix
    java_home_posix="$(resolve_posix_path "$JAVA_HOME")"
    resolved="$(find_jdk_bin "$java_home_posix" "$tool" || true)"
    if [ -z "$resolved" ]; then
      echo "Error: JAVA_HOME ('$JAVA_HOME') no contiene '$tool' en bin/." >&2
      return 1
    fi
  else
    resolved="$(command -v "$tool" || true)"
    if [ -z "$resolved" ]; then
      echo "Error: no se encontró '$tool' en PATH y JAVA_HOME no está definido." >&2
      return 1
    fi
  fi
  printf '%s\n' "$resolved"
}
