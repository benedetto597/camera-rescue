#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
# shellcheck source=scripts/lib/jdk.sh
source "$SCRIPT_DIR/lib/jdk.sh"

if [ "$#" -lt 3 ] || [ "$#" -gt 4 ]; then
  echo "Uso: $0 <apk> <versionName> <versionCode> [archivo-huella]" >&2
  exit 1
fi

APK_INPUT="$1"
EXPECTED_VERSION_NAME="$2"
EXPECTED_VERSION_CODE="$3"
FINGERPRINT_INPUT="${4:-$REPO_ROOT/app/signing-certificate.sha256}"

APK_POSIX="$(resolve_posix_path "$APK_INPUT")"
FINGERPRINT_POSIX="$(resolve_posix_path "$FINGERPRINT_INPUT")"

if [ ! -f "$APK_POSIX" ]; then
  echo "Error: no se encontró el archivo APK '$APK_INPUT'." >&2
  exit 1
fi

if [ ! -f "$FINGERPRINT_POSIX" ]; then
  echo "Error de firma: no se encontró el archivo de huella '$FINGERPRINT_INPUT'." >&2
  exit 1
fi

EXPECTED_SHA256="$(tr -d '[:space:]' < "$FINGERPRINT_POSIX" | tr '[:upper:]' '[:lower:]')"
if [[ ! "$EXPECTED_SHA256" =~ ^[0-9a-f]{64}$ ]]; then
  echo "Error de firma: la huella esperada en '$FINGERPRINT_INPUT' no es un SHA-256 hexadecimal válido de 64 caracteres." >&2
  exit 1
fi

JAVA="$(resolve_jdk_tool java)"

if [ -z "${ANDROID_HOME:-}" ]; then
  echo "Error: ANDROID_HOME no está definido." >&2
  exit 1
fi

ANDROID_HOME_POSIX="$(resolve_posix_path "$ANDROID_HOME")"
BUILD_TOOLS_DIR="$ANDROID_HOME_POSIX/build-tools/36.0.0"
APKSIGNER_JAR_POSIX="$BUILD_TOOLS_DIR/lib/apksigner.jar"

if [ ! -f "$APKSIGNER_JAR_POSIX" ]; then
  echo "Error: no se encontró apksigner.jar en '$APKSIGNER_JAR_POSIX'." >&2
  exit 1
fi

if [ -x "$BUILD_TOOLS_DIR/aapt2" ]; then
  AAPT2="$BUILD_TOOLS_DIR/aapt2"
elif [ -x "$BUILD_TOOLS_DIR/aapt2.exe" ]; then
  AAPT2="$BUILD_TOOLS_DIR/aapt2.exe"
else
  echo "Error: no se encontró aapt2 en '$BUILD_TOOLS_DIR'." >&2
  exit 1
fi

APKSIGNER_JAR_ARG="$(resolve_native_path "$APKSIGNER_JAR_POSIX")"
APK_ARG="$(resolve_native_path "$APK_POSIX")"

TMP_ERR="$(mktemp)"
trap 'rm -f "$TMP_ERR"' EXIT

# a) Verificación de firma: apksigner verify pasa, exactamente un firmante y huella SHA-256 esperada
if ! APKSIGNER_RAW="$("$JAVA" -jar "$APKSIGNER_JAR_ARG" verify --print-certs "$APK_ARG" 2>"$TMP_ERR")"; then
  echo "Error de firma: apksigner verify falló para '$APK_INPUT'." >&2
  cat "$TMP_ERR" >&2
  exit 1
fi

APKSIGNER_OUT="$(printf '%s\n' "$APKSIGNER_RAW" | tr -d '\r')"
SIGNER_DIGESTS=()
re_signer_sha256='^Signer #[0-9]+ certificate SHA-256 digest: ([0-9a-fA-F]+)[[:space:]]*$'
while IFS= read -r line; do
  if [[ "$line" =~ $re_signer_sha256 ]]; then
    digest_lower="$(printf '%s' "${BASH_REMATCH[1]}" | tr '[:upper:]' '[:lower:]')"
    SIGNER_DIGESTS+=("$digest_lower")
  fi
done <<< "$APKSIGNER_OUT"

if [ "${#SIGNER_DIGESTS[@]}" -ne 1 ]; then
  echo "Error de firma: se esperaba exactamente un firmante y se encontraron ${#SIGNER_DIGESTS[@]}." >&2
  exit 1
fi

if [ "${SIGNER_DIGESTS[0]}" != "$EXPECTED_SHA256" ]; then
  echo "Error de firma: la huella SHA-256 de la APK (${SIGNER_DIGESTS[0]}) no coincide con la firma esperada ($EXPECTED_SHA256)." >&2
  exit 1
fi

# b) Paquete, versionName, versionCode y targetSdkVersion
if ! BADGING_RAW="$("$AAPT2" dump badging "$APK_ARG" 2>"$TMP_ERR")"; then
  echo "Error: aapt2 dump badging falló para '$APK_INPUT'." >&2
  cat "$TMP_ERR" >&2
  exit 1
fi

BADGING_OUT="$(printf '%s\n' "$BADGING_RAW" | tr -d '\r')"

EXPECTED_PACKAGE="io.github.benedetto597.rescuecam"
EXPECTED_TARGET_SDK="36"

PKG_NAME=""
PKG_VERSION_NAME=""
PKG_VERSION_CODE=""
TARGET_SDK=""
IS_DEBUGGABLE=0
DECLARED_PERMISSIONS=()

re_pkg_name="[[:space:]]name='([^']*)'"
re_pkg_vname="[[:space:]]versionName='([^']*)'"
re_pkg_vcode="[[:space:]]versionCode='([^']*)'"
re_target_sdk="^targetSdkVersion:'([^']*)'[[:space:]]*$"
re_perm_name="name='([^']*)'"
re_perm_bare="^uses-permission[^:]*:'([^']*)'[[:space:]]*$"

while IFS= read -r line; do
  case "$line" in
    package:\ *)
      if [[ "$line" =~ $re_pkg_name ]]; then
        PKG_NAME="${BASH_REMATCH[1]}"
      fi
      if [[ "$line" =~ $re_pkg_vname ]]; then
        PKG_VERSION_NAME="${BASH_REMATCH[1]}"
      fi
      if [[ "$line" =~ $re_pkg_vcode ]]; then
        PKG_VERSION_CODE="${BASH_REMATCH[1]}"
      fi
      ;;
    targetSdkVersion:*)
      if [[ "$line" =~ $re_target_sdk ]]; then
        TARGET_SDK="${BASH_REMATCH[1]}"
      fi
      ;;
    application-debuggable|application-debuggable:*|application-debuggable\ *)
      IS_DEBUGGABLE=1
      ;;
    uses-permission:*|uses-permission-sdk-23:*)
      if [[ "$line" =~ $re_perm_name ]]; then
        DECLARED_PERMISSIONS+=("${BASH_REMATCH[1]}")
      elif [[ "$line" =~ $re_perm_bare ]]; then
        DECLARED_PERMISSIONS+=("${BASH_REMATCH[1]}")
      else
        DECLARED_PERMISSIONS+=("$line")
      fi
      ;;
  esac
done <<< "$BADGING_OUT"

if [ "$PKG_NAME" != "$EXPECTED_PACKAGE" ]; then
  echo "Error de paquete: se esperaba '$EXPECTED_PACKAGE' y se encontró '${PKG_NAME:-<ausente>}'." >&2
  exit 1
fi

if [ "$PKG_VERSION_NAME" != "$EXPECTED_VERSION_NAME" ]; then
  echo "Error de versión: versionName esperado '$EXPECTED_VERSION_NAME', encontrado '${PKG_VERSION_NAME:-<ausente>}'." >&2
  exit 1
fi

if [ "$PKG_VERSION_CODE" != "$EXPECTED_VERSION_CODE" ]; then
  echo "Error de versión: versionCode esperado '$EXPECTED_VERSION_CODE', encontrado '${PKG_VERSION_CODE:-<ausente>}'." >&2
  exit 1
fi

if [ "$TARGET_SDK" != "$EXPECTED_TARGET_SDK" ]; then
  echo "Error de targetSdkVersion: se esperaba '$EXPECTED_TARGET_SDK' y se encontró '${TARGET_SDK:-<ausente>}'." >&2
  exit 1
fi

# c) No depurable
if [ "$IS_DEBUGGABLE" -ne 0 ]; then
  echo "Error de seguridad: la APK es depurable (application-debuggable)." >&2
  exit 1
fi

# d) Permisos permitidos
if [ "${#DECLARED_PERMISSIONS[@]}" -gt 0 ]; then
  for perm in "${DECLARED_PERMISSIONS[@]}"; do
    case "$perm" in
      android.permission.CAMERA|android.permission.RECORD_AUDIO)
        ;;
      *)
        echo "Error de permisos: permiso no permitido en la APK: '$perm'." >&2
        exit 1
        ;;
    esac
  done
fi

echo "APK verificada: ${EXPECTED_VERSION_NAME} (${EXPECTED_VERSION_CODE})"
