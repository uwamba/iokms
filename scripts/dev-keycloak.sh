#!/usr/bin/env bash
# Runs the development Keycloak without Docker (needs Java 21).
# Downloads Keycloak once into ~/.local/share/iokms-dev, checks its SHA-1,
# imports deployment/keycloak/iokms-realm.json and listens on 127.0.0.1:8180.
# Admin console: http://localhost:8180 (admin / admin). Test users: alice/alice, bob/bob.
set -euo pipefail

VERSION="26.8.3"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOME_DIR="${HOME}/.local/share/iokms-dev"
KC="${HOME_DIR}/keycloak-${VERSION}"
ARCHIVE="keycloak-${VERSION}.tar.gz"
URL="https://github.com/keycloak/keycloak/releases/download/${VERSION}/${ARCHIVE}"

if [[ ! -x "${KC}/bin/kc.sh" ]]; then
  mkdir -p "${HOME_DIR}"
  cd "${HOME_DIR}"
  curl -fsSLO "${URL}"
  curl -fsSLO "${URL}.sha1"
  echo "$(cat "${ARCHIVE}.sha1")  ${ARCHIVE}" | sha1sum -c -
  tar -xzf "${ARCHIVE}"
fi

mkdir -p "${KC}/data/import"
cp "${ROOT}/deployment/keycloak/iokms-realm.json" "${KC}/data/import/"

export KC_BOOTSTRAP_ADMIN_USERNAME=admin
export KC_BOOTSTRAP_ADMIN_PASSWORD=admin
exec "${KC}/bin/kc.sh" start-dev --import-realm --http-port=8180 --http-host=127.0.0.1
