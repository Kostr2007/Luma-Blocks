#!/usr/bin/env bash
# Run from a machine signed in to GitHub CLI as Kostr2007.
set -euo pipefail
cd "$(dirname "$0")"
repo=Kostr2007/Luma-Blocks
if [[ "$(gh api user --jq .login)" != "Kostr2007" ]]; then
  echo 'Войдите в GitHub CLI как Kostr2007 с помощью gh auth login.' >&2
  exit 1
fi
node build.js
node --test test.js input.test.js
if [[ ! -d .git ]]; then
  git init -b main
  git add .gitignore README.md RELEASE.md index.html style.css engine.js app.js assets build.js test.js input.test.js publish.sh
  git -c user.name=Kostr2007 -c user.email=Kostr2007@users.noreply.github.com commit -m 'Luma Blocks 1.0.0'
fi
if ! gh repo view "$repo" >/dev/null 2>&1; then
  gh repo create "$repo" --public --description 'Luma Blocks · Офлайн-головоломка на стеклянном поле 8 × 8'
fi
if ! git remote get-url origin >/dev/null 2>&1; then
  git remote add origin "https://github.com/$repo.git"
fi
[[ "$(git remote get-url origin)" == "https://github.com/$repo.git" ]] || exit 1
git -c credential.helper= -c 'credential.helper=!gh auth git-credential' push origin HEAD:main
gh release create v1.0.0 dist/Luma-Blocks.html --repo "$repo" --target "$(git rev-parse HEAD)" --title 'Luma Blocks 1.0.0' --notes-file RELEASE.md
gh release view v1.0.0 --repo "$repo" --json url,assets
