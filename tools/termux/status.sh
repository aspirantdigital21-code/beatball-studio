#!/data/data/com.termux/files/usr/bin/bash
set -e
repo=aspirantdigital21-code/beatball-studio
gh run list -R "$repo" -L 3
id=$(gh run list -R "$repo" -L 1 --json databaseId --jq '.[0].databaseId')
gh run watch "$id" -R "$repo" --exit-status
