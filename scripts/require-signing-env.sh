#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 0 ]; then
  echo "Uso: $0" >&2
  exit 1
fi

REQUIRED_VARS=(
  ANDROID_KEYSTORE_BASE64
  ANDROID_KEYSTORE_PASSWORD
  ANDROID_KEY_ALIAS
  ANDROID_KEY_PASSWORD
)

MISSING=()
for var in "${REQUIRED_VARS[@]}"; do
  value="${!var:-}"
  if [ -z "${value//[[:space:]]/}" ]; then
    MISSING+=("$var")
  fi
done

if [ "${#MISSING[@]}" -gt 0 ]; then
  echo "Error: faltan variables de firma obligatorias o están vacías:" >&2
  for var in "${MISSING[@]}"; do
    echo "  - $var" >&2
  done
  exit 1
fi
