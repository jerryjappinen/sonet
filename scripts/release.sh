#!/usr/bin/env bash
# Marks a release: tags the latest commit on main as vX.Y.Z and pushes the tag, which starts
# the Release workflow (.github/workflows/release.yml). See RELEASING.md.
#
#   scripts/release.sh 1.2.0
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }

version="${1:-}"
[[ "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]] || die "usage: scripts/release.sh X.Y.Z (e.g. 1.2.0)"
(( BASH_REMATCH[2] < 1000 && BASH_REMATCH[3] < 1000 )) || die "minor and patch must be below 1000"
tag="v$version"

cd "$(git rev-parse --show-toplevel)"
[[ "$(git branch --show-current)" == main ]] || die "switch to main first"
[[ -z "$(git status --porcelain)" ]] || die "commit or stash your changes first"

git fetch --quiet --tags origin main
[[ "$(git rev-parse HEAD)" == "$(git rev-parse origin/main)" ]] || die "main isn't in sync with GitHub: pull or push first"
! git rev-parse --quiet --verify "refs/tags/$tag" >/dev/null || die "$tag already exists"

# Android (and Google Play) needs every release's version code to be higher than the last.
latest="$(git tag --list 'v[0-9]*.[0-9]*.[0-9]*' --sort=-version:refname | head -n 1)"
if [[ -n "$latest" ]]; then
    highest="$(printf '%s\n%s\n' "$latest" "$tag" | sort -V | tail -n 1)"
    [[ "$highest" == "$tag" && "$latest" != "$tag" ]] || die "$tag isn't newer than $latest"
fi

echo "Latest release: ${latest:-none}"
echo "New release:    $tag at $(git log -1 --format='%h %s')"
read -r -p "Tag and push $tag? This starts the release build and publishing. [y/N] " answer
[[ "$answer" == [yY] ]] || die "cancelled"

git tag --annotate "$tag" --message "Sonet $version"
git push origin "$tag"
echo "Pushed $tag. Follow the build under the repository's Actions tab."
