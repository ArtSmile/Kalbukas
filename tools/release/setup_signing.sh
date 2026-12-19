#!/usr/bin/env bash
set -euo pipefail

# Generates a persistent release signing keystore outside the repository,
# writes gitignored keystore.properties, and optionally uploads GitHub Actions secrets.

KEYSTORE_DIR="${HOME}/.kalbukas"
KEYSTORE_PATH="${KEYSTORE_DIR}/release.keystore"
KEY_ALIAS="kalbukas"
REPO="ArtSmile/Kalbukas"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"
PROPS_FILE="${ROOT_DIR}/keystore.properties"
UPLOAD_SECRETS=false

if [[ "${1:-}" == "--upload-secrets" ]]; then
  UPLOAD_SECRETS=true
fi

mkdir -p "$KEYSTORE_DIR"

if [[ -f "$KEYSTORE_PATH" ]]; then
  echo "Keystore already exists at: $KEYSTORE_PATH"
  read -r -s -p "Enter existing keystore password: " STORE_PASS
  echo ""
  read -r -s -p "Enter key password (press Enter if same as keystore password): " KEY_PASS
  echo ""
  KEY_PASS="${KEY_PASS:-$STORE_PASS}"
else
  read -r -s -p "Create keystore password (min 6 chars): " STORE_PASS
  echo ""
  if [[ ${#STORE_PASS} -lt 6 ]]; then
    echo "Password must be at least 6 characters." >&2
    exit 1
  fi
  read -r -s -p "Create key password (press Enter to reuse keystore password): " KEY_PASS
  echo ""
  KEY_PASS="${KEY_PASS:-$STORE_PASS}"

  keytool -genkeypair \
    -v \
    -keystore "$KEYSTORE_PATH" \
    -storetype PKCS12 \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize 4096 \
    -validity 10000 \
    -storepass "$STORE_PASS" \
    -keypass "$KEY_PASS" \
    -dname "CN=Kalbukas, O=ArtSmile, C=LT"

  chmod 600 "$KEYSTORE_PATH"
  echo "Created keystore at: $KEYSTORE_PATH"
fi

cat > "$PROPS_FILE" <<EOF
storeFile=${KEYSTORE_PATH}
storePassword=${STORE_PASS}
keyAlias=${KEY_ALIAS}
keyPassword=${KEY_PASS}
EOF
chmod 600 "$PROPS_FILE"
echo "Wrote local signing config (gitignored): $PROPS_FILE"

if [[ "$UPLOAD_SECRETS" == "true" ]]; then
  if ! command -v gh >/dev/null 2>&1; then
    echo "GitHub CLI (gh) not found. Install it or set secrets manually." >&2
    exit 1
  fi
  base64 < "$KEYSTORE_PATH" | tr -d '\n' | gh secret set KALBUKAS_KEYSTORE_BASE64 --repo "$REPO"
  printf '%s' "$STORE_PASS" | gh secret set KALBUKAS_KEYSTORE_PASSWORD --repo "$REPO"
  printf '%s' "$KEY_ALIAS" | gh secret set KALBUKAS_KEY_ALIAS --repo "$REPO"
  printf '%s' "$KEY_PASS" | gh secret set KALBUKAS_KEY_PASSWORD --repo "$REPO"
  echo "Uploaded signing secrets to ${REPO}."
else
  echo ""
  echo "To upload signing secrets for GitHub Actions, run:"
  echo "  ./tools/release/setup_signing.sh --upload-secrets"
  echo ""
  echo "Or set these secrets in https://github.com/${REPO}/settings/secrets/actions:"
  echo "  KALBUKAS_KEYSTORE_BASE64   (base64 -i ${KEYSTORE_PATH} | tr -d '\\n')"
  echo "  KALBUKAS_KEYSTORE_PASSWORD"
  echo "  KALBUKAS_KEY_ALIAS         (${KEY_ALIAS})"
  echo "  KALBUKAS_KEY_PASSWORD"
fi
echo ""
echo "IMPORTANT: back up ${KEYSTORE_PATH} and its password safely."
echo "Losing it prevents installing future updates over existing installs."
