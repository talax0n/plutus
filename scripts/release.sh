#!/usr/bin/env bash
# Publish a signed release to GitHub. Installed copies of Plutus see it within a few hours.
# Usage: scripts/release.sh <version> [release notes]      e.g. scripts/release.sh 1.1.0 "Bills tile, faster capture"
set -euo pipefail
cd "$(dirname "$0")/.."

version="${1:?usage: scripts/release.sh <version> [release notes]}"
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "version must look like 1.2.3" >&2; exit 1; }
# Releases must carry the Plutus signature, or Android refuses to install them over an existing copy.
[[ -f keystore/keystore.properties ]] || { echo "keystore/keystore.properties is missing; refusing to sign with the debug key" >&2; exit 1; }
[[ -z $(git status --porcelain) ]] || { echo "commit or stash your changes first" >&2; exit 1; }
[[ $(git branch --show-current) == main ]] || { echo "release from main" >&2; exit 1; }
! git rev-parse -q --verify "refs/tags/v$version" >/dev/null || { echo "v$version already exists" >&2; exit 1; }

gradle=app/build.gradle.kts
current=$(sed -nE 's/^ *versionName = "([^"]+)"/\1/p' "$gradle")
code=$(( $(sed -nE 's/^ *versionCode = ([0-9]+)/\1/p' "$gradle") + 1 ))
trap 'git checkout -- "$gradle"' ERR
sed -i.bak -E "s/^( *versionCode = )[0-9]+/\1$code/; s/^( *versionName = )\"[^\"]*\"/\1\"$version\"/" "$gradle" && rm "$gradle.bak"
echo "Plutus $current -> $version (versionCode $code)"

./gradlew -q testDebugUnitTest assembleRelease
mkdir -p dist
apk="dist/plutus-$version.apk"
cp app/build/outputs/apk/release/app-release.apk "$apk"
trap - ERR

git commit -qam "release: v$version"
git tag -a "v$version" -m "Plutus $version"
git push -q origin main "v$version"
if [[ -n ${2:-} ]]; then
  gh release create "v$version" "$apk" --title "Plutus $version" --notes "$2"
else
  gh release create "v$version" "$apk" --title "Plutus $version" --generate-notes
fi
