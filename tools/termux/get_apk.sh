#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo=aspirantdigital21-code/beatball-studio
dir="$HOME/storage/downloads/bb-apk"
id=${1:-$(gh run list -R "$repo" --workflow android.yml --branch main --status success -L 1 --json databaseId --jq '.[0].databaseId')}
test -n "$id"
gh run watch "$id" -R "$repo" --exit-status
rm -rf "$dir"
mkdir -p "$dir"
if ! gh run download "$id" -R "$repo" -n BeatBall-debug -D "$dir"; then
    gh release download "ci-debug-$id" -R "$repo" -p app-debug.apk -D "$dir" --clobber
fi
apk=$(find "$dir" -name '*.apk' -print -quit)
test -n "$apk" && test -s "$apk"
termux-open "$apk"
