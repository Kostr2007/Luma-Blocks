#!/usr/bin/env bash
# Publish the already signed Android APK and rebuild the offline browser edition.
set -euo pipefail
cd "$(dirname "$0")"
repo=Kostr2007/Luma-Blocks
version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' android/AndroidManifest.xml)
test -n "$version"
apk="Luma-Blocks-$version.apk"
test -f "dist/$apk" || { echo "Place the signed APK in dist/$apk first." >&2; exit 1; }
[[ "$(gh api user --jq .login)" == "Kostr2007" ]]
[[ -z "$(git status --porcelain --untracked-files=no)" ]]
[[ "$(git rev-parse HEAD)" == "$(gh api repos/$repo/commits/main --jq .sha)" ]]
node build.js
node --test test.js input.test.js
report=$("$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs "dist/$apk")
grep -q '57ae687799cc61501ee86c021573537fd1239932054086e57c99c481dce52b00' <<<"$report"
gh release create "v$version" "dist/$apk" dist/Luma-Blocks.html --repo "$repo" --target "$(git rev-parse HEAD)" --title "Luma Blocks $version" --notes-file RELEASE.md
gh release view "v$version" --repo "$repo" --json url,assets
