#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo=aspirantdigital21-code/beatball-studio
gh run list -R "$repo" --workflow android.yml --branch main -L 5
id=$(gh run list -R "$repo" --workflow android.yml --branch main -L 1 --json databaseId --jq '.[0].databaseId')
[[ "$id" =~ ^[0-9]+$ ]]
if [[ "$(gh run view "$id" -R "$repo" --json status --jq .status)" != completed ]]; then
    gh run watch "$id" -R "$repo" --exit-status
fi
[[ "$(gh run view "$id" -R "$repo" --json conclusion --jq .conclusion)" == success ]]
