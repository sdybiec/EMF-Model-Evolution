#!/usr/bin/env bash
#
# Bump the EModel version everywhere the number lives, in one step.
#
#   ./bump-version.sh 1.2.0
#
# CI-friendly versioning keeps the Maven version in ONE property (release.version, in the root and
# releng poms); dev builds are ${release.version}-SNAPSHOT and `mvn -Prelease` publishes
# ${release.version}. The only thing that can't reference that property is the two Tycho feature.xml
# versions (literal OSGi versions), so this script updates the property AND the feature versions
# together, keeping the whole stack — Maven coordinates, OSGi bundle versions (derived), and the p2
# features — on one number.
#
# After bumping, review `git diff`, then cut the release:
#
#   git commit -am "Release 1.2.0" && git tag v1.2.0
#   mvn -Peclipse-ui -Prelease install             # framework + tooling bundles at :1.2.0
#   mvn -Prelease -f releng/pom.xml clean verify   # p2 site, all _1.2.0.jar
#
# (On Windows, run this from Git Bash; or make the same four edits by hand — see releng/README.md.)
#
set -euo pipefail

new="${1:-}"
if [[ ! "$new" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "usage: $(basename "$0") <major.minor.patch>   e.g. $(basename "$0") 1.2.0" >&2
  exit 2
fi

root="$(cd "$(dirname "$0")" && pwd)"
cur="$(sed -nE 's|.*<release\.version>([^<]+)</release\.version>.*|\1|p' "$root/pom.xml" | head -1)"
if [[ -z "$cur" ]]; then
  echo "error: could not read <release.version> from pom.xml" >&2
  exit 1
fi
if [[ "$cur" == "$new" ]]; then
  echo "already at $new; nothing to do"
  exit 0
fi
echo "Bumping $cur -> $new"

# 1. The Maven single source of truth (both reactors).
for pom in "$root/pom.xml" "$root/releng/pom.xml"; do
  sed -i -E "s|<release\.version>[^<]*</release\.version>|<release.version>${new}</release.version>|" "$pom"
done

# 2. The Tycho feature versions (literal; exact-replace the current feature version, never the
#    <plugin version="0.0.0"> references).
for feature in "$root/releng/com.humanfactor.emf.emodel.feature/feature.xml" \
               "$root/releng/com.humanfactor.emf.emodel.runtime.feature/feature.xml"; do
  sed -i -E "s|(version=\")${cur}(\")|\1${new}\2|" "$feature"
done

echo "Done. Review with: git diff"
echo "Then:  git commit -am 'Release ${new}' && git tag v${new}"
echo "       mvn -Peclipse-ui -Prelease install"
echo "       mvn -Prelease -f releng/pom.xml clean verify"
