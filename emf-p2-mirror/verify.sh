#!/usr/bin/env bash
#
# verify.sh — offline smoke test of the emf-p2-mirror repository.
#
# Proves the mirrored EMF runtime artifacts resolve and function with Maven in
# OFFLINE mode. Run ./mirror.sh first (it populates ./repository).
#
# Maven's offline mode does not read remote repositories — even file:// ones —
# so a "Maven-installable" mirror has to be installed into a local repository to
# be resolved offline. This script installs the mirror's artifacts into the
# local cache (authoritative for the mirrored GAVs, which are never on Central),
# then builds smoke/ with -o. A green build proves the mirror is complete and
# usable with no network access.
#
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

REPO_DIR="${REPO_DIR:-${HERE}/repository}"
LOCAL_CACHE="${LOCAL_CACHE:-${HOME}/.m2/repository}"

if [ ! -d "$REPO_DIR/org/eclipse/emf/org.eclipse.emf.ecore" ]; then
  echo "ERROR: mirror not populated at ${REPO_DIR}. Run ./mirror.sh first." >&2
  exit 1
fi

# Install the mirror into the local cache so an offline build resolves it. The
# mirror is authoritative for these exact versions (they are not on Central), so
# overwriting any stale local copy is intentional.
echo "Installing mirror into local cache: ${LOCAL_CACHE}/org/eclipse/emf"
mkdir -p "${LOCAL_CACHE}/org/eclipse/emf"
cp -R "${REPO_DIR}/org/eclipse/emf/." "${LOCAL_CACHE}/org/eclipse/emf/"

echo
echo "Verifying mirror offline"
mvn -o -f "${HERE}/smoke/pom.xml" test
echo
echo "OK — mirrored EMF artifacts resolved and functioned offline."
