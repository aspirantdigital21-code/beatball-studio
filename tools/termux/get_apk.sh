#!/data/data/com.termux/files/usr/bin/bash
set -e
repo=aspirantdigital21-code/beatball-studio
dir="$HOME/storage/downloads/bb-apk"
id=$(gh run list -R "$repo" --workflow android.yml --branch main --status success -L 1 --json databaseId --jq '.[0].databaseId')
test -n "$id"
rm -rf "$dir"
gh run download "$id" -R "$repo" -n BeatBall-debug -D "$dir"
termux-open "$(find "$dir" -name '*.apk' -print -quit)"
